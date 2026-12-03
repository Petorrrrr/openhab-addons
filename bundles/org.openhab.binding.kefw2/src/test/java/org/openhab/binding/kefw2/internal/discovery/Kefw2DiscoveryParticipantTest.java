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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.Map;

import javax.jmdns.ServiceInfo;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.junit.jupiter.api.Test;
import org.openhab.binding.kefw2.internal.Kefw2BindingConstants;
import org.openhab.core.config.discovery.DiscoveryResult;
import org.openhab.core.thing.Thing;

/**
 * Tests for {@link Kefw2DiscoveryParticipant}, using the TXT record format of a real LSX II.
 *
 * @author Peter van Amerongen - Initial contribution
 */
@NonNullByDefault
public class Kefw2DiscoveryParticipantTest {

    private final Kefw2DiscoveryParticipant participant = new Kefw2DiscoveryParticipant();

    private static ServiceInfo mockService(Map<String, @Nullable String> txt, String... ipv4)
            throws UnknownHostException {
        ServiceInfo service = mock(ServiceInfo.class);
        when(service.getQualifiedName()).thenReturn("001122334455@LSXII._kef-info._tcp.local.");
        txt.forEach((key, value) -> when(service.getPropertyString(key)).thenReturn(value));
        Inet4Address[] addresses = new Inet4Address[ipv4.length];
        for (int i = 0; i < ipv4.length; i++) {
            addresses[i] = (Inet4Address) InetAddress.getByName(ipv4[i]);
        }
        when(service.getInet4Addresses()).thenReturn(addresses);
        return service;
    }

    private static Map<String, @Nullable String> lsx2Txt() {
        return Map.of("manufacturer", "KEF", "mac", "00:11:22:aa:bb:cc", "modelName", "LSX II", "model", "SP4041",
                "name", "Living Room", "serialNumber", "LSX2G00000X00R2G", "version", "3.1.141.0x0a4f556");
    }

    @Test
    public void createsResultFromKefInfoAnnouncement() throws UnknownHostException {
        DiscoveryResult result = participant.createResult(mockService(lsx2Txt(), "192.168.1.50"));

        assertNotNull(result);
        assertEquals("kefw2:speaker:001122aabbcc", result.getThingUID().getAsString());
        assertEquals("Living Room", result.getLabel());
        assertEquals(Thing.PROPERTY_MAC_ADDRESS, result.getRepresentationProperty());
        assertEquals("00:11:22:AA:BB:CC", result.getProperties().get(Thing.PROPERTY_MAC_ADDRESS));
        assertEquals("192.168.1.50", result.getProperties().get(Kefw2BindingConstants.CONFIG_HOSTNAME));
        assertEquals("SP4041", result.getProperties().get(Thing.PROPERTY_MODEL_ID));
        assertEquals("LSX2G00000X00R2G", result.getProperties().get(Thing.PROPERTY_SERIAL_NUMBER));
    }

    @Test
    public void ignoresOtherManufacturers() throws UnknownHostException {
        Map<String, @Nullable String> txt = new HashMap<>(lsx2Txt());
        txt.put("manufacturer", "Other");
        assertNull(participant.createResult(mockService(txt, "192.168.1.50")));
    }

    @Test
    public void ignoresAnnouncementWithoutIpv4Address() throws UnknownHostException {
        assertNull(participant.createResult(mockService(lsx2Txt())));
    }
}
