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

/**
 * Now-playing information as reported by {@code player:player/data}.
 *
 * @param state player state, e.g. {@code playing}, {@code paused} or {@code stopped}
 * @param title track title, if any
 * @param artist track artist, if any
 * @param album album name, if any
 * @param coverUrl URL of the cover art, if any
 *
 * @author Peter van Amerongen - Initial contribution
 */
@NonNullByDefault
public record PlayerData(String state, @Nullable String title, @Nullable String artist, @Nullable String album,
        @Nullable String coverUrl) {

    public static final PlayerData EMPTY = new PlayerData("stopped", null, null, null, null);

    public boolean isPlaying() {
        return "playing".equals(state);
    }
}
