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

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.openhab.core.thing.ThingTypeUID;

/**
 * The {@link Kefw2BindingConstants} class defines common constants, which are
 * used across the whole binding.
 *
 * @author Peter van Amerongen - Initial contribution
 */
@NonNullByDefault
public class Kefw2BindingConstants {

    private static final String BINDING_ID = "kefw2";

    // Thing Type UIDs
    public static final ThingTypeUID THING_TYPE_SPEAKER = new ThingTypeUID(BINDING_ID, "speaker");

    // Channel ids
    public static final String CHANNEL_POWER = "power";
    public static final String CHANNEL_SOURCE = "source";
    public static final String CHANNEL_VOLUME = "volume";
    public static final String CHANNEL_MUTE = "mute";
    public static final String CHANNEL_CONTROL = "control";
    public static final String CHANNEL_TITLE = "title";
    public static final String CHANNEL_ARTIST = "artist";
    public static final String CHANNEL_ALBUM = "album";
    public static final String CHANNEL_COVER = "cover";

    // Configuration parameters
    public static final String CONFIG_HOSTNAME = "hostname";

    // Thing properties
    public static final String PROPERTY_DEVICE_NAME = "deviceName";

    // Speaker API paths
    public static final String PATH_PHYSICAL_SOURCE = "settings:/kef/play/physicalSource";
    public static final String PATH_VOLUME = "player:volume";
    public static final String PATH_MUTE = "settings:/mediaPlayer/mute";
    public static final String PATH_PLAYER_DATA = "player:player/data";
    public static final String PATH_PLAYER_CONTROL = "player:player/control";
    public static final String PATH_DEVICE_NAME = "settings:/deviceName";
    public static final String PATH_MAC_ADDRESS = "settings:/system/primaryMacAddress";
    public static final String PATH_MODEL_NAME = "settings:/kef/host/modelName";
    public static final String PATH_FIRMWARE = "settings:/releasetext";

    // Special source values
    public static final String SOURCE_STANDBY = "standby";
    public static final String SOURCE_POWER_ON = "powerOn";

    public static final int VOLUME_STEP = 2;
}
