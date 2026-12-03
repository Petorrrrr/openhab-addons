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
 * Thrown when communication with a KEF W2 speaker fails or returns unexpected data.
 *
 * @author Peter van Amerongen - Initial contribution
 */
@NonNullByDefault
public class KefApiException extends Exception {

    private static final long serialVersionUID = 1L;

    public KefApiException(String message) {
        super(message);
    }

    public KefApiException(String message, @Nullable Throwable cause) {
        super(message, cause);
    }
}
