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

import java.util.Locale;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;

/**
 * Normalizes MAC addresses so that discovery results and handler properties match.
 *
 * @author Peter van Amerongen - Initial contribution
 */
@NonNullByDefault
public final class MacAddressUtil {

    private MacAddressUtil() {
    }

    /**
     * Returns the MAC address as upper case hex pairs separated by colons, e.g. {@code 84:17:15:03:35:12}.
     *
     * @return the normalized address, or {@code null} if the input does not contain exactly 12 hex digits
     */
    public static @Nullable String normalize(@Nullable String mac) {
        if (mac == null) {
            return null;
        }
        String hex = mac.replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.ROOT);
        if (hex.length() != 12) {
            return null;
        }
        StringBuilder result = new StringBuilder(17);
        for (int i = 0; i < 12; i += 2) {
            if (i > 0) {
                result.append(':');
            }
            result.append(hex, i, i + 2);
        }
        return result.toString();
    }
}
