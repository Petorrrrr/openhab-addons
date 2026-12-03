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

import static org.junit.jupiter.api.Assertions.*;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link MacAddressUtil}.
 *
 * @author Peter van Amerongen - Initial contribution
 */
@NonNullByDefault
public class MacAddressUtilTest {

    @Test
    public void normalizesCommonFormats() {
        assertEquals("00:11:22:AA:BB:CC", MacAddressUtil.normalize("00:11:22:aa:bb:cc"));
        assertEquals("00:11:22:AA:BB:CC", MacAddressUtil.normalize("001122AABBCC"));
        assertEquals("00:11:22:AA:BB:CC", MacAddressUtil.normalize("00-11-22-aa-bb-cc"));
    }

    @Test
    public void rejectsInvalidInput() {
        assertNull(MacAddressUtil.normalize(null));
        assertNull(MacAddressUtil.normalize(""));
        assertNull(MacAddressUtil.normalize("00:11:22"));
    }
}
