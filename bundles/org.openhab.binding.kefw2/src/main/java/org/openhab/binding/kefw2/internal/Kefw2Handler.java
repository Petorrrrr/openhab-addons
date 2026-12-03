/*
 * Copyright (c) 2010-2026 Contributors to the openHAB project
 *
 * See the NOTICE file(s) distributed with this work for additional
 * information.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package org.openhab.binding.kefw2.internal;

import static org.openhab.binding.kefw2.internal.Kefw2BindingConstants.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.eclipse.jetty.client.HttpClient;
import org.eclipse.jetty.client.api.Request;
import org.openhab.binding.kefw2.internal.api.KefApiClient;
import org.openhab.binding.kefw2.internal.api.KefApiException;
import org.openhab.binding.kefw2.internal.api.KefEvent;
import org.openhab.binding.kefw2.internal.api.PlayerData;
import org.openhab.core.library.types.IncreaseDecreaseType;
import org.openhab.core.library.types.NextPreviousType;
import org.openhab.core.library.types.OnOffType;
import org.openhab.core.library.types.PercentType;
import org.openhab.core.library.types.PlayPauseType;
import org.openhab.core.library.types.StringType;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.thing.binding.BaseThingHandler;
import org.openhab.core.types.Command;
import org.openhab.core.types.RefreshType;
import org.openhab.core.types.State;
import org.openhab.core.types.UnDefType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The {@link Kefw2Handler} controls a single KEF W2 platform speaker.
 * <p>
 * Changes are pushed by the speaker's event queue. A slower periodic poll resynchronizes all channels and
 * re-creates the event queue when it was lost, e.g. after the speaker restarted.
 *
 * @author Peter van Amerongen - Initial contribution
 */
@NonNullByDefault
public class Kefw2Handler extends BaseThingHandler {

    private static final List<String> EVENT_PATHS = List.of(PATH_PHYSICAL_SOURCE, PATH_VOLUME, PATH_MUTE,
            PATH_PLAYER_DATA);
    private static final int EVENT_TIMEOUT_SECONDS = 10;

    private final Logger logger = LoggerFactory.getLogger(Kefw2Handler.class);
    private final HttpClient httpClient;
    // Incremented whenever the event queue is (re)started or stopped, so callbacks of an old queue are ignored.
    private final AtomicInteger eventGeneration = new AtomicInteger();

    private volatile @Nullable KefApiClient api;
    private volatile @Nullable Request eventRequest;
    private volatile boolean eventsActive;
    private @Nullable ScheduledFuture<?> pollJob;
    private boolean propertiesFetched;
    private int currentVolume;
    private boolean playing;
    private @Nullable String lastCoverUrl;

    public Kefw2Handler(Thing thing, HttpClient httpClient) {
        super(thing);
        this.httpClient = httpClient;
    }

    @Override
    public void initialize() {
        Kefw2Configuration config = getConfigAs(Kefw2Configuration.class);
        String hostname = config.hostname.trim();
        if (hostname.isEmpty()) {
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.CONFIGURATION_ERROR,
                    "@text/offline.conf-error-no-host");
            return;
        }
        api = new KefApiClient(httpClient, hostname);
        propertiesFetched = false;
        lastCoverUrl = null;
        updateStatus(ThingStatus.UNKNOWN);

        int interval = Math.max(1, config.refreshInterval);
        pollJob = scheduler.scheduleWithFixedDelay(this::poll, 0, interval, TimeUnit.SECONDS);
    }

    @Override
    public void dispose() {
        ScheduledFuture<?> job = pollJob;
        if (job != null) {
            job.cancel(true);
            pollJob = null;
        }
        api = null;
        stopEvents();
    }

    @Override
    public void handleCommand(ChannelUID channelUID, Command command) {
        KefApiClient api = this.api;
        if (api == null) {
            return;
        }
        if (command instanceof RefreshType) {
            // All channels are kept up to date by events and polling.
            return;
        }
        try {
            switch (channelUID.getId()) {
                case CHANNEL_POWER -> {
                    if (command instanceof OnOffType onOff) {
                        api.setSource(onOff == OnOffType.ON ? SOURCE_POWER_ON : SOURCE_STANDBY);
                    }
                }
                case CHANNEL_SOURCE -> {
                    if (command instanceof StringType source) {
                        api.setSource(source.toString());
                    }
                }
                case CHANNEL_VOLUME -> handleVolume(api, command);
                case CHANNEL_MUTE -> {
                    if (command instanceof OnOffType onOff) {
                        api.setMute(onOff == OnOffType.ON);
                    }
                }
                case CHANNEL_CONTROL -> handleControl(api, command);
                default -> logger.debug("Command {} for read-only channel {} ignored", command, channelUID);
            }
        } catch (KefApiException e) {
            logger.debug("Failed to send command {} to {}: {}", command, channelUID, e.getMessage());
            setCommunicationError(e);
        }
    }

    private void handleVolume(KefApiClient api, Command command) throws KefApiException {
        int target;
        if (command instanceof PercentType percent) {
            target = percent.intValue();
        } else if (command instanceof IncreaseDecreaseType incDec) {
            target = currentVolume + (incDec == IncreaseDecreaseType.INCREASE ? VOLUME_STEP : -VOLUME_STEP);
        } else {
            return;
        }
        target = Math.max(0, Math.min(100, target));
        api.setVolume(target);
        updateVolume(target);
    }

    private void handleControl(KefApiClient api, Command command) throws KefApiException {
        if (command instanceof PlayPauseType playPause) {
            // The speaker only offers a play/pause toggle, so only send it when the state must change.
            boolean wantPlaying = playPause == PlayPauseType.PLAY;
            if (wantPlaying != playing) {
                api.control("pause");
                playing = wantPlaying;
                updateState(CHANNEL_CONTROL, playPause);
            }
        } else if (command instanceof NextPreviousType nextPrevious) {
            api.control(nextPrevious == NextPreviousType.NEXT ? "next" : "previous");
        }
    }

    private synchronized void poll() {
        KefApiClient api = this.api;
        if (api == null) {
            return;
        }
        try {
            if (!propertiesFetched) {
                fetchProperties(api);
            }

            String source = api.getString(PATH_PHYSICAL_SOURCE);
            int volume = api.getInt(PATH_VOLUME);
            boolean mute = api.getBoolean(PATH_MUTE);
            PlayerData playerData = SOURCE_STANDBY.equals(source) ? PlayerData.EMPTY : api.getPlayerData();
            if (this.api == null) {
                // Disposed while the requests were running.
                return;
            }
            updateSource(source);
            updateVolume(volume);
            updateState(CHANNEL_MUTE, OnOffType.from(mute));
            updatePlayer(api, playerData);
            updateStatus(ThingStatus.ONLINE);

            if (!eventsActive) {
                startEvents(api);
            }
        } catch (KefApiException e) {
            logger.debug("Polling speaker failed: {}", e.getMessage());
            stopEvents();
            setCommunicationError(e);
        }
    }

    private void startEvents(KefApiClient api) {
        try {
            String queueId = api.subscribe(EVENT_PATHS);
            logger.debug("Subscribed to speaker events with queue {}", queueId);
            eventsActive = true;
            pollEvents(api, queueId, eventGeneration.incrementAndGet());
        } catch (KefApiException e) {
            logger.debug("Could not subscribe to speaker events, relying on polling: {}", e.getMessage());
        }
    }

    private void pollEvents(KefApiClient api, String queueId, int generation) {
        if (generation != eventGeneration.get()) {
            return;
        }
        eventRequest = api.pollEvents(queueId, EVENT_TIMEOUT_SECONDS, new KefApiClient.EventListener() {
            @Override
            public void onEvents(List<KefEvent> events) {
                // Leave the Jetty thread; handling may download cover art.
                scheduler.execute(() -> {
                    handleEvents(events, generation);
                    pollEvents(api, queueId, generation);
                });
            }

            @Override
            public void onError(KefApiException e) {
                if (generation == eventGeneration.get()) {
                    logger.debug("Event queue stopped, relying on polling until it is re-created: {}", e.getMessage());
                    eventsActive = false;
                }
            }
        });
    }

    private synchronized void handleEvents(List<KefEvent> events, int generation) {
        KefApiClient api = this.api;
        if (api == null || generation != eventGeneration.get()) {
            return;
        }
        for (KefEvent event : events) {
            try {
                switch (event.path()) {
                    case PATH_PHYSICAL_SOURCE -> updateSource(event.stringValue());
                    case PATH_VOLUME -> updateVolume(event.intValue());
                    case PATH_MUTE -> updateState(CHANNEL_MUTE, OnOffType.from(event.booleanValue()));
                    case PATH_PLAYER_DATA -> updatePlayer(api, event.playerData());
                    default -> logger.trace("Ignoring event for {}", event.path());
                }
            } catch (KefApiException e) {
                logger.debug("Ignoring malformed event for {}: {}", event.path(), e.getMessage());
            }
        }
    }

    private void stopEvents() {
        eventGeneration.incrementAndGet();
        eventsActive = false;
        Request request = eventRequest;
        eventRequest = null;
        if (request != null) {
            request.abort(new CancellationException("Event queue stopped"));
        }
    }

    private void setCommunicationError(KefApiException e) {
        if (api == null) {
            // Disposed while the request was running.
            return;
        }
        String detail = String.valueOf(e.getMessage()).replace('"', '\'');
        updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.COMMUNICATION_ERROR,
                "@text/offline.comm-error [\"" + detail + "\"]");
    }

    private void updateSource(String source) {
        boolean on = !SOURCE_STANDBY.equals(source);
        updateState(CHANNEL_POWER, OnOffType.from(on));
        updateState(CHANNEL_SOURCE, on ? new StringType(source) : UnDefType.UNDEF);
    }

    private void updateVolume(int volume) {
        currentVolume = Math.max(0, Math.min(100, volume));
        updateState(CHANNEL_VOLUME, new PercentType(currentVolume));
    }

    private void updatePlayer(KefApiClient api, PlayerData data) {
        playing = data.isPlaying();
        updateState(CHANNEL_CONTROL, playing ? PlayPauseType.PLAY : PlayPauseType.PAUSE);
        updateState(CHANNEL_TITLE, toState(data.title()));
        updateState(CHANNEL_ARTIST, toState(data.artist()));
        updateState(CHANNEL_ALBUM, toState(data.album()));

        String coverUrl = data.coverUrl();
        if (isLinked(CHANNEL_COVER) && !Objects.equals(coverUrl, lastCoverUrl)) {
            lastCoverUrl = coverUrl;
            State cover = UnDefType.UNDEF;
            if (coverUrl != null && !coverUrl.isBlank()) {
                try {
                    cover = api.getImage(coverUrl);
                } catch (KefApiException e) {
                    logger.debug("Could not download cover art from {}: {}", coverUrl, e.getMessage());
                }
            }
            updateState(CHANNEL_COVER, cover);
        }
    }

    private void fetchProperties(KefApiClient api) {
        Map<String, String> properties = new HashMap<>(editProperties());
        // Retried on the next poll until the MAC address is known.
        propertiesFetched = putMacAddress(api, properties);
        putProperty(api, properties, Thing.PROPERTY_MODEL_ID, PATH_MODEL_NAME);
        putProperty(api, properties, Thing.PROPERTY_FIRMWARE_VERSION, PATH_FIRMWARE);
        putProperty(api, properties, PROPERTY_DEVICE_NAME, PATH_DEVICE_NAME);
        updateProperties(properties);
    }

    private boolean putMacAddress(KefApiClient api, Map<String, String> properties) {
        try {
            String mac = MacAddressUtil.normalize(api.getString(PATH_MAC_ADDRESS));
            if (mac != null) {
                // Same format as the discovery result, so both resolve to one thing.
                properties.put(Thing.PROPERTY_MAC_ADDRESS, mac);
                return true;
            }
        } catch (KefApiException e) {
            logger.debug("Could not read MAC address: {}", e.getMessage());
        }
        return false;
    }

    private boolean putProperty(KefApiClient api, Map<String, String> properties, String key, String path) {
        // Not every firmware supports every path.
        try {
            properties.put(key, api.getString(path));
            return true;
        } catch (KefApiException e) {
            logger.debug("Could not read property {} ({}): {}", key, path, e.getMessage());
            return false;
        }
    }

    private static State toState(@Nullable String value) {
        return value == null || value.isBlank() ? UnDefType.UNDEF : new StringType(value);
    }
}
