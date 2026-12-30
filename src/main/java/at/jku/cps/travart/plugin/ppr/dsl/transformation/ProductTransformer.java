/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Transforms the products of a PPR-DSL model to UVL.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import java.util.HashSet;
import java.util.Set;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.product.Product;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group.GroupType;

/**
 * Only partial products become features. The other products are the complete
 * products that can be built from them.
 */
class ProductTransformer extends ElementTransformer {

	private static final String PRODUCT_ROOT = "product";

	private final AssemblySequence assemblySequence;

	ProductTransformer(final FeatureModel model, final AssemblySequence assemblySequence) {
		super(model, PRODUCT_ROOT, assemblySequence.getProducts().values().stream().map(PprElement::new)
				.filter(PprElement::isPartial).toList());
		this.assemblySequence = assemblySequence;
	}

	@Override
	protected GroupType groupBelowRoot(final PprElement element) {
		return GroupType.OPTIONAL;
	}

	@Override
	protected void deriveParent(final PprElement element) {
		super.deriveParent(element);
		final Product product = assemblySequence.getProducts().get(element.id());
		if (element.implemented().size() != 1 && !product.getChildren().isEmpty()) {
			final Set<Feature> children = new HashSet<>();
			product.getChildren().forEach(child -> children.add(getFeature(child.getId())));
			TraVarTUtils.addGroup(model, children, getFeature(element.id()), GroupType.OPTIONAL);
		}
		// Several implemented products cannot all be the parent
		element.implemented().forEach(implemented -> addRequires(element.id(), implemented));
	}

	/** The parts that an abstract complete product requires are in every product. */
	@Override
	protected void deriveMandatoryFeatures() {
		for (final Product product : assemblySequence.getProducts().values()) {
			if (product.isAbstract() && !new PprElement(product).isPartial()) {
				product.getRequires().stream().map(PprElement::new).filter(PprElement::isPartial)
						.forEach(required -> makePathMandatory(getFeature(required.id())));
			}
		}
	}

	private void makePathMandatory(final Feature feature) {
		if (TraVarTUtils.isRoot(feature) || !TraVarTUtils.hasParentFeature(feature)) {
			return;
		}
		if (!TraVarTUtils.isInGroup(feature, GroupType.MANDATORY)) {
			TraVarTUtils.setGroup(model, feature, feature.getParentFeature(), GroupType.MANDATORY);
		}
		makePathMandatory(feature.getParentFeature());
	}
}
