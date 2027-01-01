/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *     @author Prankur Agarwal
 *
 * Reports a constraint of a PPR-DSL model that cannot be read.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.exception;

/** Is thrown when a constraint of a PPR-DSL model cannot be read. */
public class ParserException extends RuntimeException {

    /**
     *
     */
    private static final long serialVersionUID = 1L;

    /**
     * Creates a new parser exception with the given message.
     *
     * @param message a string.
     */
    public ParserException(final String message) {
        super(message);
    }

    /**
     * Creates a new parser exception with the given sub exception.
     *
     * @param e an exception.
     */
    public ParserException(final Exception e) {
        super(e);
    }
}
