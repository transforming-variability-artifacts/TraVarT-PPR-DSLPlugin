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
 * Transforms PPR-DSL to UVL with the strategy ONE_WAY.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.core.factory.impl.CoreModelFactory;
import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.jku.cps.travart.core.optimize.DefaultCoreModelOptimizer;
import at.jku.cps.travart.plugin.ppr.dsl.exception.ParserException;
import at.jku.cps.travart.plugin.ppr.dsl.parser.ConstraintDefinitionParser;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.constraint.Constraint;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;

public class PprDslToFeatureModelTransformer {

	private final CoreModelFactory factory = CoreModelFactory.getInstance();

	public FeatureModel transform(final AssemblySequence asq, final String modelName)
			throws NotSupportedVariabilityTypeException {
		final FeatureModel fm = factory.create();
		final Feature root = factory.createFeature(modelName);
		TraVarTUtils.addFeature(fm, root);
		TraVarTUtils.setAbstract(root, true);
		TraVarTUtils.setRoot(fm, root);
		TraVarTUtils.setExtendedFeatureModel(fm, true);
		new ProductTransformer(fm, asq).transform();
		new ResourceTransformer(fm, asq).transform();
		new ProcessTransformer(fm, asq).transform();
		createGlobalConstraints(fm, asq);
		removeEmptyGroups(root);
		DefaultCoreModelOptimizer.getInstance().optimize(fm);
		return fm;
	}

	private void createGlobalConstraints(final FeatureModel fm, final AssemblySequence asq)
			throws NotSupportedVariabilityTypeException {
		final ConstraintDefinitionParser parser = new ConstraintDefinitionParser(fm, asq);
		for (final Constraint constraint : asq.getGlobalConstraints()) {
			try {
				TraVarTUtils.addOwnConstraint(fm, parser.parse(constraint.getDefinition()));
			} catch (final ParserException e) {
				throw new NotSupportedVariabilityTypeException("Cannot transform the constraint \""
						+ constraint.getDefinition() + "\": " + e.getMessage());
			}
		}
	}

	/** Groups become empty when their features move. UVL files with them cannot be read. */
	private void removeEmptyGroups(final Feature feature) {
		feature.getChildren().removeIf(group -> group.getFeatures().isEmpty());
		feature.getChildren().forEach(group -> group.getFeatures().forEach(this::removeEmptyGroups));
	}
}
