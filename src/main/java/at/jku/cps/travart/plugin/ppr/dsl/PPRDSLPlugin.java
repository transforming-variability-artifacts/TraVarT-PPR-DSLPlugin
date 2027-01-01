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
 * Entry point for the plugin framework.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl;

import org.pf4j.Plugin;
import org.pf4j.PluginWrapper;

/** The entry point of the plugin, which is loaded by the plugin library PF4J. */
public class PPRDSLPlugin extends Plugin {
    public PPRDSLPlugin(PluginWrapper wrapper) {
        super(wrapper);
    }
}
