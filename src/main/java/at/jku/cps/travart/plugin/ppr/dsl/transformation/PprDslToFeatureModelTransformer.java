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

import java.util.Set;
import java.util.TreeSet;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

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

	private static final Logger LOGGER = LogManager.getLogger();

	private final CoreModelFactory factory = CoreModelFactory.getInstance();
	private final String prefix;

	public PprDslToFeatureModelTransformer() {
		this("");
	}

	/** @param prefix added to the names of the features above all products, processes and resources */
	PprDslToFeatureModelTransformer(final String prefix) {
		this.prefix = prefix;
	}

	public FeatureModel transform(final AssemblySequence asq, final String modelName)
			throws NotSupportedVariabilityTypeException {
		final FeatureModel fm = createModel(asq, modelName);
		new ProductParts(asq).warnAboutMissingAttributes();
		optimize(fm);
		return fm;
	}

	/** Creates the model as the rules describe it. */
	FeatureModel createModel(final AssemblySequence asq, final String modelName)
			throws NotSupportedVariabilityTypeException {
		final FeatureModel fm = factory.create();
		// The command line uses the name of the file, but names in UVL have no dots
		final Feature root = factory.createFeature(modelName.replace('.', '_'));
		TraVarTUtils.addFeature(fm, root);
		TraVarTUtils.setAbstract(root, true);
		TraVarTUtils.setRoot(fm, root);
		TraVarTUtils.setExtendedFeatureModel(fm, true);
		new ProductTransformer(fm, prefix + DefaultPprDslTransformationProperties.PRODUCT_ROOT, asq).transform();
		new ElementTransformer(fm, prefix + DefaultPprDslTransformationProperties.RESOURCE_ROOT,
				asq.getResources().values().stream().map(PprElement::new).toList()).transform();
		new ProcessTransformer(fm, prefix + DefaultPprDslTransformationProperties.PROCESS_ROOT, asq).transform();
		createGlobalConstraints(fm, asq);
		removeEmptyGroups(root);
		return fm;
	}

	private void optimize(final FeatureModel fm) {
		final Set<String> removed = new TreeSet<>(fm.getFeatureMap().keySet());
		DefaultCoreModelOptimizer.getInstance().optimize(fm);
		removed.removeAll(fm.getFeatureMap().keySet());
		if (!removed.isEmpty()) {
			LOGGER.warn("Not part of the UVL model, because their constraints contradict each other: {}", removed);
		}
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
