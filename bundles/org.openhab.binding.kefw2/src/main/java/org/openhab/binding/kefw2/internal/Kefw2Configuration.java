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

/**
 * The {@link Kefw2Configuration} class contains fields mapping thing configuration parameters.
 *
 * @author Peter van Amerongen - Initial contribution
 */
@NonNullByDefault
public class Kefw2Configuration {

    /** Hostname or IP address of the speaker. */
    public String hostname = "";

    /** Interval in seconds for a full resynchronization; regular changes are pushed by the speaker. */
    public int refreshInterval = 60;
}
