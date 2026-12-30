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
 * Reports a UVL constraint that cannot be written in the PPR-DSL.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.exception;

public class NotSupportedConstraintType extends Exception {

    private static final long serialVersionUID = 6564597146968910891L;

    public NotSupportedConstraintType(final String message) {
        super(message);
    }

    public NotSupportedConstraintType(final Exception e) {
        super(e);
    }

}
