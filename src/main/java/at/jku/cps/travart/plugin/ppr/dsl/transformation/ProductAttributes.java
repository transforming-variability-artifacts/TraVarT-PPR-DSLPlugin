/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Transforms the attributes of UVL features to attributes of products.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import at.jku.cps.travart.core.transformation.DefaultModelTransformationProperties;
import at.sqi.ppr.dsl.reader.constants.DslAttributeConstants;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.NamedObject;
import de.vill.model.Attribute;
import de.vill.model.Feature;
import de.vill.model.constraint.Constraint;

/**
 * A PPR-DSL model defines its attributes once for all products. A product
 * without a value keeps none, because the definitions have no default value.
 */
class ProductAttributes {

	/** The kind of elements that have the attribute. */
	static final String PRODUCT = "Product";

	private static final Logger LOGGER = LogManager.getLogger();

	/** The PPR-DSL already uses these names. */
	private static final Set<String> USED = Set.of(DslAttributeConstants.NAME_ATTRIBUTE,
			DslAttributeConstants.ISABSTRACT_ATTRIBUTE, DslAttributeConstants.PARENTS, DslAttributeConstants.CHILDREN,
			DslAttributeConstants.IMPLEMENTS, DslAttributeConstants.REQUIRES, DslAttributeConstants.EXCLUDES,
			DslAttributeConstants.CONSTRAINTS, DefaultPprDslTransformationProperties.PARTIAL_PRODUCT_ATTRIBUTE);

	private final AssemblySequence asq;
	private final Set<String> lost = new TreeSet<>();

	ProductAttributes(final AssemblySequence asq) {
		this.asq = asq;
	}

	/** Adds the attributes of a feature and of all features below it. */
	void add(final Feature root) {
		addRecursively(root);
		if (!lost.isEmpty()) {
			LOGGER.warn("The PPR-DSL cannot store the attributes {}, they are lost", lost);
		}
	}

	private void addRecursively(final Feature feature) {
		for (final Attribute<?> attribute : feature.getAttributes().values()) {
			if (isPossible(attribute)) {
				final NamedObject value = new NamedObject(define(attribute));
				value.setValue(attribute.getValue());
				asq.getProducts().get(feature.getFeatureName()).getAttributes().put(attribute.getName(), value);
			} else if (!isTransformedDifferently(attribute)) {
				lost.add(attribute.getName());
			}
		}
		feature.getChildren().forEach(group -> group.getFeatures().forEach(this::addRecursively));
	}

	private boolean isPossible(final Attribute<?> attribute) {
		final Object value = attribute.getValue();
		return !isTransformedDifferently(attribute) && !USED.contains(attribute.getName())
				&& !attribute.getName().matches(".*[:\"{}\\[\\]].*")
				&& (value instanceof Number || value instanceof Boolean
						|| value instanceof String text && !text.contains("\"") && !text.contains("\n"))
				&& define(attribute).getType().equals(type(attribute));
	}

	private boolean isTransformedDifferently(final Attribute<?> attribute) {
		return attribute.getName().equals(DefaultModelTransformationProperties.ABSTRACT_ATTRIBUTE)
				|| attribute.getName().equals(DefaultModelTransformationProperties.EXTENDED_FEATURE_MODEL) || attribute.getValue() instanceof Constraint
				|| attribute.getValue() instanceof Collection<?> values
						&& values.stream().allMatch(Constraint.class::isInstance);
	}

	private String type(final Attribute<?> attribute) {
		return attribute.getValue() instanceof Number ? "Number"
				: attribute.getValue() instanceof Boolean ? "Boolean" : "String";
	}

	/** The first feature with the attribute decides its type. */
	private NamedObject define(final Attribute<?> attribute) {
		return asq.getDefinedAttributes().computeIfAbsent(attribute.getName(), name -> {
			final NamedObject definition = new NamedObject();
			definition.setName(name);
			definition.setType(type(attribute));
			definition.setEntityType(PRODUCT);
			asq.getProductAttributes().put(name, definition);
			return definition;
		});
	}
}
