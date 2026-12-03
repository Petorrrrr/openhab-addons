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
package org.openhab.binding.kefw2.internal.api;

import static org.openhab.binding.kefw2.internal.Kefw2BindingConstants.*;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.eclipse.jetty.client.HttpClient;
import org.eclipse.jetty.client.api.ContentResponse;
import org.eclipse.jetty.client.api.Request;
import org.eclipse.jetty.client.api.Result;
import org.eclipse.jetty.client.util.BufferingResponseListener;
import org.eclipse.jetty.client.util.StringContentProvider;
import org.eclipse.jetty.http.HttpMethod;
import org.eclipse.jetty.http.HttpStatus;
import org.openhab.core.library.types.RawType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/**
 * Client for the HTTP/JSON API of KEF W2 platform speakers (LSX II, LS50 Wireless II, LS60).
 * <p>
 * Values are read with {@code GET /api/getData?path=...&roles=value} and written with a JSON
 * {@code POST /api/setData}. Values are typed JSON objects, e.g. {@code {"type":"i32_","i32_":30}}.
 * Changes can be followed through an event queue ({@code /api/event/modifyQueue} and
 * {@code /api/event/pollQueue}).
 *
 * @author Peter van Amerongen - Initial contribution
 */
@NonNullByDefault
public class KefApiClient {

    private static final int TIMEOUT_SECONDS = 5;

    private final Logger logger = LoggerFactory.getLogger(KefApiClient.class);
    private final HttpClient httpClient;
    private final String baseUrl;

    public KefApiClient(HttpClient httpClient, String hostname) {
        this.httpClient = httpClient;
        this.baseUrl = "http://" + hostname + "/api/";
    }

    public String getString(String path) throws KefApiException {
        return extractTyped(getValue(path)).getAsString();
    }

    public int getInt(String path) throws KefApiException {
        return toInt(extractTyped(getValue(path)), path);
    }

    public boolean getBoolean(String path) throws KefApiException {
        return extractTyped(getValue(path)).getAsBoolean();
    }

    public PlayerData getPlayerData() throws KefApiException {
        return parsePlayerData(getValue(PATH_PLAYER_DATA));
    }

    public RawType getImage(String url) throws KefApiException {
        ContentResponse response = send(httpClient.newRequest(url));
        String mediaType = response.getMediaType();
        return new RawType(response.getContent(), mediaType != null ? mediaType : RawType.DEFAULT_MIME_TYPE);
    }

    private JsonObject getValue(String path) throws KefApiException {
        Request request = httpClient.newRequest(baseUrl + "getData").param("path", path).param("roles", "value");
        return parseValue(send(request).getContentAsString());
    }

    /**
     * Creates an event queue on the speaker that reports changes of the given paths.
     *
     * @return the id of the new queue
     */
    public String subscribe(List<String> paths) throws KefApiException {
        JsonArray subscribe = new JsonArray();
        for (String path : paths) {
            JsonObject item = new JsonObject();
            item.addProperty("path", path);
            item.addProperty("type", "itemWithValue");
            subscribe.add(item);
        }
        JsonObject body = new JsonObject();
        body.add("subscribe", subscribe);
        body.add("unsubscribe", new JsonArray());
        Request request = httpClient.newRequest(baseUrl + "event/modifyQueue").method(HttpMethod.POST)
                .content(new StringContentProvider("application/json", body.toString(), StandardCharsets.UTF_8));
        return parseQueueId(send(request).getContentAsString());
    }

    /**
     * Long-polls the event queue without blocking the calling thread. The speaker answers as soon as
     * something changes, or with an empty list after {@code timeoutSeconds}.
     *
     * @return the running request, so that it can be aborted
     */
    public Request pollEvents(String queueId, int timeoutSeconds, EventListener listener) {
        Request request = httpClient.newRequest(baseUrl + "event/pollQueue").param("queueId", queueId)
                .param("timeout", String.valueOf(timeoutSeconds))
                .timeout(timeoutSeconds + TIMEOUT_SECONDS, TimeUnit.SECONDS);
        request.send(new BufferingResponseListener() {
            @Override
            public void onComplete(@Nullable Result result) {
                if (result == null || result.isFailed()) {
                    Throwable failure = result != null ? result.getFailure() : null;
                    listener.onError(new KefApiException("Event queue request failed: " + failure, failure));
                } else if (result.getResponse().getStatus() != HttpStatus.OK_200) {
                    listener.onError(
                            new KefApiException("Event queue returned HTTP " + result.getResponse().getStatus()));
                } else {
                    try {
                        String body = getContentAsString(StandardCharsets.UTF_8);
                        listener.onEvents(parseEvents(body != null ? body : ""));
                    } catch (KefApiException e) {
                        listener.onError(e);
                    }
                }
            }
        });
        return request;
    }

    /**
     * Receives the outcome of {@link #pollEvents}. Called on a Jetty thread, so implementations must not block.
     */
    public interface EventListener {
        void onEvents(List<KefEvent> events);

        void onError(KefApiException e);
    }

    public void setSource(String source) throws KefApiException {
        setValue(PATH_PHYSICAL_SOURCE, typed("kefPhysicalSource", source));
    }

    public void setVolume(int volume) throws KefApiException {
        JsonObject value = new JsonObject();
        value.addProperty("type", "i32_");
        value.addProperty("i32_", volume);
        setValue(PATH_VOLUME, value);
    }

    public void setMute(boolean mute) throws KefApiException {
        JsonObject value = new JsonObject();
        value.addProperty("type", "bool_");
        value.addProperty("bool_", mute);
        setValue(PATH_MUTE, value);
    }

    /**
     * Sends a player control command. Known commands: {@code pause} (toggles play/pause), {@code next},
     * {@code previous}.
     */
    public void control(String command) throws KefApiException {
        JsonObject value = new JsonObject();
        value.addProperty("control", command);
        setData(PATH_PLAYER_CONTROL, "activate", value);
    }

    private void setValue(String path, JsonObject value) throws KefApiException {
        setData(path, "value", value);
    }

    private void setData(String path, String role, JsonObject value) throws KefApiException {
        // Current firmware only accepts setData as POST with a JSON body; GET returns HTTP 405.
        String body = buildSetDataBody(path, role, value);
        logger.trace("KEF setData body: {}", body);
        Request request = httpClient.newRequest(baseUrl + "setData").method(HttpMethod.POST)
                .content(new StringContentProvider("application/json", body, StandardCharsets.UTF_8));
        send(request);
    }

    static String buildSetDataBody(String path, String role, JsonObject value) {
        JsonObject body = new JsonObject();
        body.addProperty("path", path);
        body.addProperty("roles", role);
        body.add("value", value);
        return body.toString();
    }

    private ContentResponse send(Request request) throws KefApiException {
        logger.trace("KEF request: {}", request.getURI());
        try {
            ContentResponse response = request.timeout(TIMEOUT_SECONDS, TimeUnit.SECONDS).send();
            if (response.getStatus() != HttpStatus.OK_200) {
                throw new KefApiException("HTTP " + response.getStatus() + " for " + request.getURI() + ": "
                        + response.getContentAsString());
            }
            logger.trace("KEF response: {}", response.getContentAsString());
            return response;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new KefApiException("Interrupted", e);
        } catch (TimeoutException | ExecutionException e) {
            throw new KefApiException("Communication with speaker failed: " + e.getMessage(), e);
        }
    }

    private static JsonObject typed(String type, String value) {
        JsonObject obj = new JsonObject();
        obj.addProperty("type", type);
        obj.addProperty(type, value);
        return obj;
    }

    /**
     * Parses a getData response, which is a JSON array containing a single value object.
     */
    static JsonObject parseValue(String body) throws KefApiException {
        try {
            JsonElement root = JsonParser.parseString(body);
            if (root.isJsonArray()) {
                JsonArray array = root.getAsJsonArray();
                if (!array.isEmpty() && array.get(0).isJsonObject()) {
                    return array.get(0).getAsJsonObject();
                }
            } else if (root.isJsonObject()) {
                return root.getAsJsonObject();
            }
        } catch (JsonParseException | IllegalStateException e) {
            throw new KefApiException("Invalid JSON from speaker: " + body, e);
        }
        throw new KefApiException("Unexpected response from speaker: " + body);
    }

    /**
     * Extracts the payload of a typed value such as {@code {"type":"i32_","i32_":30}}.
     */
    static JsonElement extractTyped(JsonObject value) throws KefApiException {
        JsonElement type = value.get("type");
        if (type != null && type.isJsonPrimitive()) {
            JsonElement payload = value.get(type.getAsString());
            if (payload != null && payload.isJsonPrimitive()) {
                return payload;
            }
        }
        throw new KefApiException("Unexpected value format: " + value);
    }

    static int toInt(JsonElement value, String path) throws KefApiException {
        try {
            return value.getAsInt();
        } catch (NumberFormatException e) {
            throw new KefApiException("Expected a number for " + path + " but got " + value, e);
        }
    }

    /**
     * Parses the modifyQueue response, a JSON string such as {@code "{5cc55d6f-...}"}.
     */
    static String parseQueueId(String body) throws KefApiException {
        try {
            JsonElement root = JsonParser.parseString(body);
            if (root.isJsonPrimitive() && !root.getAsString().isBlank()) {
                return root.getAsString();
            }
        } catch (JsonParseException e) {
            throw new KefApiException("Invalid event queue id: " + body, e);
        }
        throw new KefApiException("Invalid event queue id: " + body);
    }

    /**
     * Parses a pollQueue response, a JSON array of {@code {"path":...,"itemValue":{...}}} objects.
     */
    static List<KefEvent> parseEvents(String body) throws KefApiException {
        JsonElement root;
        try {
            root = JsonParser.parseString(body);
        } catch (JsonParseException e) {
            throw new KefApiException("Invalid event data: " + body, e);
        }
        if (!root.isJsonArray()) {
            throw new KefApiException("Unexpected event data: " + body);
        }
        List<KefEvent> events = new ArrayList<>();
        for (JsonElement element : root.getAsJsonArray()) {
            if (element.isJsonObject()) {
                String path = getString(element.getAsJsonObject(), "path");
                if (path != null) {
                    events.add(new KefEvent(path, getObject(element.getAsJsonObject(), "itemValue")));
                }
            }
        }
        return events;
    }

    static PlayerData parsePlayerData(JsonObject data) {
        String state = getString(data, "state");
        JsonObject trackRoles = getObject(data, "trackRoles");
        if (trackRoles == null) {
            return new PlayerData(state != null ? state : PlayerData.EMPTY.state(), null, null, null, null);
        }
        JsonObject metaData = getObject(getObject(trackRoles, "mediaData"), "metaData");
        return new PlayerData(state != null ? state : PlayerData.EMPTY.state(), getString(trackRoles, "title"),
                getString(metaData, "artist"), getString(metaData, "album"), getString(trackRoles, "icon"));
    }

    private static @Nullable JsonObject getObject(@Nullable JsonObject parent, String key) {
        if (parent != null) {
            JsonElement element = parent.get(key);
            if (element != null && element.isJsonObject()) {
                return element.getAsJsonObject();
            }
        }
        return null;
    }

    private static @Nullable String getString(@Nullable JsonObject parent, String key) {
        if (parent != null) {
            JsonElement element = parent.get(key);
            if (element != null && element.isJsonPrimitive()) {
                return element.getAsString();
            }
        }
        return null;
    }
}
