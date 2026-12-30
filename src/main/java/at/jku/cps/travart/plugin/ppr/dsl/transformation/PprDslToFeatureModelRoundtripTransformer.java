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

import static at.jku.cps.travart.core.transformation.DefaultModelTransformationProperties.ABSTRACT_ATTRIBUTE;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.ATTRIBUTE_DEFAULT_VALUE_KEY_PRAEFIX;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.ATTRIBUTE_DESCRIPTION_KEY_PRAEFIX;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.ATTRIBUTE_ID_KEY_PRAEFIX;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.ATTRIBUTE_TYPE_KEY_PRAEFIX;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.ATTRIBUTE_UNIT_KEY_PRAEFIX;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.ATTRIBUTE_VALUE_KEY_PRAEFIX;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.CHILDREN_PRODUCTS_LIST_NAME_NR_;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.CHILDREN_PRODUCTS_LIST_SIZE;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.IMPLEMENTED_PRODUCTS_LIST_NAME_NR_;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.IMPLEMENTED_PRODUCTS_LIST_SIZE;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.NAME_ATTRIBUTE_KEY;

import java.util.ArrayList;
import java.util.List;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.NamedObject;
import at.sqi.ppr.model.product.Product;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.NotConstraint;

public class PprDslToFeatureModelRoundtripTransformer {
	private FeatureModel model;
	private final List<de.vill.model.constraint.Constraint> constraints = new ArrayList<>();

	public FeatureModel transform(final AssemblySequence asq, final String modelName)
			throws NotSupportedVariabilityTypeException {
		model = new FeatureModel();
		transformProducts(asq);
		deriveFeatureTree(asq);
		transformConstraints(asq);
		final String rootName = TraVarTUtils.deriveFeatureModelRoot(model, modelName);

		// the root feature is already a tree with all the features
		model.setRootFeature(model.getFeatureMap().get(rootName));

		// add constraints
		model.getOwnConstraints().addAll(constraints);

		// return the final model
		return model;
	}

	private void transformProducts(final AssemblySequence asq) {
		for (final Product product : asq.getProducts().values()) {
			final Feature feature = new Feature(product.getId());
			if (product.isAbstract()) {
				TraVarTUtils.addAttribute(feature, ABSTRACT_ATTRIBUTE, Boolean.TRUE);
			}
			storeNameAttributeAsProperty(feature, product.getName());
			storeChildrenAttributeAsProperty(feature, product.getChildren());
			for (final NamedObject attribute : product.getAttributes().values()) {
				storeCustomAttributesAsProperty(feature, attribute);
			}

			model.getFeatureMap().put(feature.getFeatureName(), feature);
		}
	}

	private void deriveFeatureTree(final AssemblySequence asq) {
		for (final Product product : asq.getProducts().values()) {
			final Feature feature = model.getFeatureMap().get(product.getId());
			if (!product.getImplementedProducts().isEmpty() && product.getImplementedProducts().size() == 1) {
				final Product parentProduct = product.getImplementedProducts().get(0);
				final Feature parentFeature = model.getFeatureMap().get(parentProduct.getId());
				final Group optionalGroup = new Group(Group.GroupType.OPTIONAL);
				optionalGroup.getFeatures().add(feature);
				parentFeature.addChildren(optionalGroup);
				model.getFeatureMap().put(parentFeature.getFeatureName(), parentFeature);
			} else {
				// no tree can be derived, but constraints for each of the implemented products
				// (Product requires implemented products)
				for (final Product implemented : product.getImplementedProducts()) {
					final Feature impFeature = model.getFeatureMap().get(implemented.getId());
					assert impFeature != null;
					if (!TraVarTUtils.isParentOf(feature, impFeature)) {
						constraints.add(new ImplicationConstraint(TraVarTUtils.createLiteral(feature.getFeatureName()),
								TraVarTUtils.createLiteral(impFeature.getFeatureName())));
					}
				}
			}
			// store the implemented products also as attributes to restore them in the
			// roundtrip
			storeImplementedProductsAsProperties(feature, product.getImplementedProducts());
		}
	}

	private void transformConstraints(final AssemblySequence asq) {
		for (final Product product : asq.getProducts().values()) {
			final Feature child = model.getFeatureMap().get(product.getId());
			assert child != null;
			// requires constraints
			for (final Product required : product.getRequires()) {
				final Feature parent = model.getFeatureMap().get(required.getId());
				assert parent != null;
				if (!TraVarTUtils.isParentOf(child, parent)) {
					constraints.add(new ImplicationConstraint(TraVarTUtils.createLiteral(child.getFeatureName()),
							TraVarTUtils.createLiteral(parent.getFeatureName())));
				}
			}
			// excludes constraints
			for (final Product excluded : product.getExcludes()) {
				final Feature parent = model.getFeatureMap().get(excluded.getId());
				assert parent != null;
				if (!TraVarTUtils.isParentOf(child, parent)) {
					constraints.add(new ImplicationConstraint(TraVarTUtils.createLiteral(child.getFeatureName()),
							new NotConstraint(TraVarTUtils.createLiteral(parent.getFeatureName()))));
				}
			}
		}
	}

	private void storeNameAttributeAsProperty(final Feature feature, final String name) {
		if (name != null) {
			TraVarTUtils.addAttribute(feature, NAME_ATTRIBUTE_KEY, name);
		}
	}

	private void storeCustomAttributesAsProperty(final Feature feature, final NamedObject attribute) {
		// mandatory
		TraVarTUtils.addAttribute(feature, ATTRIBUTE_ID_KEY_PRAEFIX + attribute.getName(), attribute.getName());
		TraVarTUtils.addAttribute(feature, ATTRIBUTE_DESCRIPTION_KEY_PRAEFIX + attribute.getName(), attribute.getDescription());
		TraVarTUtils.addAttribute(feature, ATTRIBUTE_TYPE_KEY_PRAEFIX + attribute.getName(), attribute.getType());
		TraVarTUtils.addAttribute(feature, ATTRIBUTE_DEFAULT_VALUE_KEY_PRAEFIX + attribute.getName(),
				attribute.getDefaultValueObject().toString());
		// optional
		if (attribute.getUnit() != null) {
			TraVarTUtils.addAttribute(feature, ATTRIBUTE_UNIT_KEY_PRAEFIX + attribute.getName(), attribute.getUnit());
		}
		if (attribute.getValueObject() != null) {
			TraVarTUtils.addAttribute(feature, ATTRIBUTE_VALUE_KEY_PRAEFIX + attribute.getName(), attribute.getValueObject().toString());
		}
	}

	private void storeImplementedProductsAsProperties(final Feature feature, final List<Product> implementedProducts) {
		// store the size of implemented products
		TraVarTUtils.addAttribute(feature, IMPLEMENTED_PRODUCTS_LIST_SIZE, implementedProducts.size());
		// store the names of the implemented products
		for (int i = 0; i < implementedProducts.size(); i++) {
			TraVarTUtils.addAttribute(feature, IMPLEMENTED_PRODUCTS_LIST_NAME_NR_ + i, implementedProducts.get(i).getId());
		}
	}

	private void storeChildrenAttributeAsProperty(final Feature feature, final List<Product> childProducts) {
		// store the size of child products
		TraVarTUtils.addAttribute(feature, CHILDREN_PRODUCTS_LIST_SIZE, childProducts.size());
		// store the names of the implemented products
		for (int i = 0; i < childProducts.size(); i++) {
			TraVarTUtils.addAttribute(feature, CHILDREN_PRODUCTS_LIST_NAME_NR_ + i, childProducts.get(i).getId());
		}
	}
}
