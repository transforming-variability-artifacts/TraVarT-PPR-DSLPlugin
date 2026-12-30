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
 * Transforms PPR-DSL to UVL with the strategy ROUNDTRIP.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import java.util.Optional;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.sqi.ppr.model.AssemblySequence;
import de.vill.model.FeatureModel;

/**
 * Restores a model that was written in UVL. All others are transformed with the
 * rules of the strategy ONE_WAY, and their original elements are stored. Such a
 * model is not optimized, so that every element keeps its feature.
 */
public class PprDslToFeatureModelRoundtripTransformer {

	public FeatureModel transform(final AssemblySequence asq, final String modelName)
			throws NotSupportedVariabilityTypeException {
		final Optional<FeatureModel> original = new UvlModelRestorer(asq).restore();
		if (original.isPresent()) {
			return original.get();
		}
		final FeatureModel model = new PprDslToFeatureModelTransformer().createModel(asq, modelName);
		new ProductParts(asq).warnAboutMissingAttributes();
		new PprMetadata(model).write(asq);
		return model;
	}
}
