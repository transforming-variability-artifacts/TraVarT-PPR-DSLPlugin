/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Calls the transformation for the direction and the strategy.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.core.common.IModelTransformer;
import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.sqi.ppr.model.AssemblySequence;
import de.vill.model.FeatureModel;

public class PprModelTransformerImpl implements IModelTransformer<AssemblySequence> {

	@Override
	public FeatureModel transform(final AssemblySequence assemblySequence, final String name,
			final STRATEGY level, final boolean intermediate) throws NotSupportedVariabilityTypeException {
		try {
			if (level == STRATEGY.ROUNDTRIP) {
				final PprDslToFeatureModelRoundtripTransformer pprDslToFeatureModelRoundtripTransformer = new PprDslToFeatureModelRoundtripTransformer();
				return pprDslToFeatureModelRoundtripTransformer.transform(assemblySequence, name);
			}
			final PprDslToFeatureModelTransformer pprDslToFeatureModelTransformer = new PprDslToFeatureModelTransformer();

			return pprDslToFeatureModelTransformer.transform(assemblySequence, name);
		} catch (NotSupportedVariabilityTypeException | ReflectiveOperationException e) {
			throw new NotSupportedVariabilityTypeException(e);
		}
	}

	@Override
	public AssemblySequence transform(final FeatureModel featureModel, final String name,
			final STRATEGY level, final boolean intermediate) throws NotSupportedVariabilityTypeException {
		try {
			if (level == STRATEGY.ROUNDTRIP) {
				final FeatureModelToPprDslRoundtripTransformer featureModelToPprDslRoundtripTransformer = new FeatureModelToPprDslRoundtripTransformer();
				return featureModelToPprDslRoundtripTransformer.transform(featureModel);
			}
			final FeatureModelToPprDslTransformer featureModelToPprDslTransformer = new FeatureModelToPprDslTransformer();
			return featureModelToPprDslTransformer.transform(featureModel);
		} catch (NotSupportedVariabilityTypeException | ReflectiveOperationException e) {
			throw new NotSupportedVariabilityTypeException(e);
		}
	}
}
