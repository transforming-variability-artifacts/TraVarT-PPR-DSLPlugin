/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Warns about the properties of features that the PPR-DSL does not have.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.FeatureType;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** The PPR-DSL has no types and cardinalities of products, processes and resources. */
class FeatureProperties {

    private static final Logger LOGGER = LogManager.getLogger();

    private final FeatureModel model;

    FeatureProperties(final FeatureModel model) {
        this.model = model;
    }

    void warnAboutLostOnes() {
        final long types = model.getFeatureMap().values().stream()
                .map(Feature::getFeatureType)
                .filter(type -> type != null && type != FeatureType.BOOL)
                .count();
        if (types > 0) {
            LOGGER.warn("The PPR-DSL has only products that are used or not, the types of {} features are lost", types);
        }
        final long cardinalities = model.getFeatureMap().values().stream()
                .filter(feature -> feature.getCardinality() != null)
                .count();
        if (cardinalities > 0) {
            LOGGER.warn("The PPR-DSL has no cardinalities of products, {} of them are lost", cardinalities);
        }
    }
}
