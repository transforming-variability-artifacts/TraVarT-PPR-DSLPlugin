/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Transforms the resources of a PPR-DSL model to UVL.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import static at.jku.cps.travart.core.transformation.DefaultModelTransformationProperties.INSTANCE_CARDINALTIY;
import static at.jku.cps.travart.core.transformation.DefaultModelTransformationProperties.INSTANCE_CARDINALTIY_DELIMITER;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.sqi.ppr.model.AssemblySequence;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;

/** A resource can be used several times, so it stores how many instances are possible. */
class ResourceTransformer extends ElementTransformer {

	private static final String RESOURCE_ROOT = "resource";
	private static final String ANY_NUMBER = 1 + INSTANCE_CARDINALTIY_DELIMITER + Integer.MAX_VALUE;

	ResourceTransformer(final FeatureModel model, final AssemblySequence assemblySequence) {
		super(model, RESOURCE_ROOT, assemblySequence.getResources().values().stream().map(PprElement::new).toList());
	}

	@Override
	protected void addAttributes(final Feature feature, final PprElement element) {
		if (!element.isAbstract()) {
			TraVarTUtils.addAttribute(feature, INSTANCE_CARDINALTIY, ANY_NUMBER);
		}
	}
}
