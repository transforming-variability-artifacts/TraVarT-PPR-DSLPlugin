/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * The file format of the PPR-DSL.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.io;

import at.jku.cps.travart.core.common.Format;

/** The name and the file format of the PPR-DSL. */
public final class PprDslFormat {

    public static final String LANGUAGE_NAME = "PPR-DSL";
    public static final String FILE_EXTENSION = ".dsl";
    public static final Format DSL_FORMAT = new Format("dsl", FILE_EXTENSION, true, true);

    private PprDslFormat() {}
}
