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
package org.openhab.binding.kefw2.internal.discovery;

import static org.openhab.binding.kefw2.internal.Kefw2BindingConstants.*;

import java.net.Inet4Address;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.jmdns.ServiceInfo;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.binding.kefw2.internal.MacAddressUtil;
import org.openhab.core.config.discovery.DiscoveryResult;
import org.openhab.core.config.discovery.DiscoveryResultBuilder;
import org.openhab.core.config.discovery.mdns.MDNSDiscoveryParticipant;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingTypeUID;
import org.openhab.core.thing.ThingUID;
import org.osgi.service.component.annotations.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Discovers KEF W2 speakers through their {@code _kef-info._tcp} mDNS announcement.
 *
 * @author Peter van Amerongen - Initial contribution
 */
@NonNullByDefault
@Component(configurationPid = "discovery.kefw2")
public class Kefw2DiscoveryParticipant implements MDNSDiscoveryParticipant {

    private static final String SERVICE_TYPE = "_kef-info._tcp.local.";
    private static final String VENDOR = "KEF";

    private final Logger logger = LoggerFactory.getLogger(Kefw2DiscoveryParticipant.class);

    @Override
    public Set<ThingTypeUID> getSupportedThingTypeUIDs() {
        return Set.of(THING_TYPE_SPEAKER);
    }

    @Override
    public String getServiceType() {
        return SERVICE_TYPE;
    }

    @Override
    public @Nullable DiscoveryResult createResult(ServiceInfo service) {
        String mac = getKefMacAddress(service);
        String host = getIpv4Address(service);
        if (mac == null || host == null) {
            return null;
        }
        ThingUID thingUID = toThingUID(mac);
        String modelName = service.getPropertyString("modelName");
        String name = service.getPropertyString("name");

        Map<String, Object> properties = new HashMap<>();
        properties.put(CONFIG_HOSTNAME, host);
        properties.put(Thing.PROPERTY_MAC_ADDRESS, mac);
        properties.put(Thing.PROPERTY_VENDOR, VENDOR);
        // Model code such as "SP4041", matching what the handler reads from the speaker
        putIfPresent(properties, Thing.PROPERTY_MODEL_ID, service.getPropertyString("model"));
        putIfPresent(properties, Thing.PROPERTY_SERIAL_NUMBER, service.getPropertyString("serialNumber"));

        String label = name != null && !name.isBlank() ? name : modelName != null ? modelName : "KEF Speaker";
        logger.debug("Discovered KEF speaker {} ({}) at {}", label, mac, host);
        return DiscoveryResultBuilder.create(thingUID).withProperties(properties).withLabel(label)
                .withRepresentationProperty(Thing.PROPERTY_MAC_ADDRESS).build();
    }

    @Override
    public @Nullable ThingUID getThingUID(ServiceInfo service) {
        String mac = getKefMacAddress(service);
        return mac != null ? toThingUID(mac) : null;
    }

    private @Nullable String getKefMacAddress(ServiceInfo service) {
        if (!VENDOR.equalsIgnoreCase(service.getPropertyString("manufacturer"))) {
            return null;
        }
        String mac = MacAddressUtil.normalize(service.getPropertyString("mac"));
        if (mac == null) {
            logger.debug("Ignoring KEF announcement without valid MAC address: {}", service.getQualifiedName());
        }
        return mac;
    }

    private static ThingUID toThingUID(String mac) {
        return new ThingUID(THING_TYPE_SPEAKER, mac.replace(":", "").toLowerCase(Locale.ROOT));
    }

    private static @Nullable String getIpv4Address(ServiceInfo service) {
        Inet4Address[] addresses = service.getInet4Addresses();
        return addresses.length > 0 ? addresses[0].getHostAddress() : null;
    }

    private static void putIfPresent(Map<String, Object> properties, String key, @Nullable String value) {
        if (value != null && !value.isBlank()) {
            properties.put(key, value);
        }
    }
}
