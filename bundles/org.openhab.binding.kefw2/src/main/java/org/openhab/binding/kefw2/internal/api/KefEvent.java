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

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;

import com.google.gson.JsonObject;

/**
 * A change notification from the speaker's event queue.
 *
 * @param path the API path that changed, e.g. {@code player:volume}
 * @param value the new value, or {@code null} if the event carries none
 *
 * @author Peter van Amerongen - Initial contribution
 */
@NonNullByDefault
public record KefEvent(String path, @Nullable JsonObject value) {

    public String stringValue() throws KefApiException {
        return KefApiClient.extractTyped(requireValue()).getAsString();
    }

    public int intValue() throws KefApiException {
        return KefApiClient.toInt(KefApiClient.extractTyped(requireValue()), path);
    }

    public boolean booleanValue() throws KefApiException {
        return KefApiClient.extractTyped(requireValue()).getAsBoolean();
    }

    public PlayerData playerData() throws KefApiException {
        return KefApiClient.parsePlayerData(requireValue());
    }

    private JsonObject requireValue() throws KefApiException {
        JsonObject value = this.value;
        if (value == null) {
            throw new KefApiException("Event for " + path + " has no value");
        }
        return value;
    }
}
