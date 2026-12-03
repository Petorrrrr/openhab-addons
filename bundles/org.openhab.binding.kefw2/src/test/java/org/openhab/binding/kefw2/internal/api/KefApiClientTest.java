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

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;

/**
 * Tests for the JSON parsing in {@link KefApiClient}.
 *
 * @author Peter van Amerongen - Initial contribution
 */
@NonNullByDefault
public class KefApiClientTest {

    @Test
    public void parsesIntValue() throws KefApiException {
        assertEquals(30,
                KefApiClient.extractTyped(KefApiClient.parseValue("[{\"type\":\"i32_\",\"i32_\":30}]")).getAsInt());
    }

    @Test
    public void parsesBoolValue() throws KefApiException {
        assertTrue(KefApiClient.extractTyped(KefApiClient.parseValue("[{\"type\":\"bool_\",\"bool_\":true}]"))
                .getAsBoolean());
    }

    @Test
    public void parsesSourceValue() throws KefApiException {
        String body = "[{\"type\":\"kefPhysicalSource\",\"kefPhysicalSource\":\"wifi\"}]";
        assertEquals("wifi", KefApiClient.extractTyped(KefApiClient.parseValue(body)).getAsString());
    }

    @Test
    public void rejectsInvalidResponses() {
        assertThrows(KefApiException.class, () -> KefApiClient.parseValue("[]"));
        assertThrows(KefApiException.class, () -> KefApiClient.parseValue("not json {"));
        assertThrows(KefApiException.class, () -> KefApiClient.extractTyped(KefApiClient.parseValue("[{\"foo\":1}]")));
    }

    @Test
    public void parsesPlayerData() throws KefApiException {
        String body = """
                [{"state":"playing","trackRoles":{"title":"Song","icon":"http://host/cover.jpg",
                  "mediaData":{"metaData":{"artist":"Artist","album":"Album"}}}}]
                """;
        PlayerData data = KefApiClient.parsePlayerData(KefApiClient.parseValue(body));
        assertTrue(data.isPlaying());
        assertEquals("Song", data.title());
        assertEquals("Artist", data.artist());
        assertEquals("Album", data.album());
        assertEquals("http://host/cover.jpg", data.coverUrl());
    }

    @Test
    public void buildsSetDataBody() {
        JsonObject value = new JsonObject();
        value.addProperty("type", "i32_");
        value.addProperty("i32_", 25);
        assertEquals("{\"path\":\"player:volume\",\"roles\":\"value\",\"value\":{\"type\":\"i32_\",\"i32_\":25}}",
                KefApiClient.buildSetDataBody("player:volume", "value", value));
    }

    @Test
    public void parsesRealAirPlayPlayerData() throws IOException, KefApiException {
        PlayerData data = KefApiClient
                .parsePlayerData(KefApiClient.parseValue(readResource("player-data-airplay.json")));
        assertTrue(data.isPlaying());
        assertEquals("Beside Me (Gothek D.C. remix)", data.title());
        assertEquals("Electro-Prompt", data.artist());
        assertEquals("In Search of Sunrise 5: Los Angeles", data.album());
        assertNotNull(data.coverUrl());
        assertTrue(data.coverUrl().startsWith("http://192.168.1.50:80/file/stream/"));
    }

    private String readResource(String name) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/" + name)) {
            assertNotNull(in, "Missing test resource " + name);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    public void parsesQueueId() throws KefApiException {
        assertEquals("{5cc55d6f-ea8b-4e94-9dee-4eca6595843b}",
                KefApiClient.parseQueueId("\"{5cc55d6f-ea8b-4e94-9dee-4eca6595843b}\""));
        assertThrows(KefApiException.class, () -> KefApiClient.parseQueueId("[]"));
    }

    @Test
    public void parsesRealVolumeEvent() throws IOException, KefApiException {
        List<KefEvent> events = KefApiClient.parseEvents(readResource("poll-queue-volume.json"));
        assertEquals(1, events.size());
        assertEquals("player:volume", events.get(0).path());
        assertEquals(21, events.get(0).intValue());
    }

    @Test
    public void parsesEmptyEventList() throws KefApiException {
        assertTrue(KefApiClient.parseEvents("[]").isEmpty());
        assertThrows(KefApiException.class, () -> KefApiClient.parseEvents("{}"));
    }

    @Test
    public void eventWithoutValueThrows() throws KefApiException {
        KefEvent event = KefApiClient.parseEvents("[{\"itemType\":\"remove\",\"path\":\"player:volume\"}]").get(0);
        assertThrows(KefApiException.class, event::intValue);
    }

    @Test
    public void parsesEmptyPlayerData() throws KefApiException {
        PlayerData data = KefApiClient.parsePlayerData(KefApiClient.parseValue("[{\"state\":\"stopped\"}]"));
        assertFalse(data.isPlaying());
        assertNull(data.title());
        assertNull(data.coverUrl());
    }
}
