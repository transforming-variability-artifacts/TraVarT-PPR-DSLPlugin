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
 * Transforms UVL to PPR-DSL with the strategy ROUNDTRIP.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.sqi.ppr.model.AssemblySequence;
import de.vill.model.FeatureModel;

/** Restores a model that was written in the PPR-DSL. All others are stored for the way back. */
public class FeatureModelToPprDslRoundtripTransformer {

    /** Transforms a model to the PPR-DSL. If it was written in the PPR-DSL, the original is restored. */
    public AssemblySequence transform(final FeatureModel model) throws NotSupportedVariabilityTypeException {
        if (!new PprMetadata(model).exists()) {
            // The model was written in UVL
            final AssemblySequence transformed = new FeatureModelToPprDslTransformer().transform(model);
            new UvlMetadata(transformed).write(model);
            return transformed;
        }
        final AssemblySequence asq = new PprMetadataReader(model).read();
        new PprModelUpdater(asq, model).update();
        return asq;
    }
}
