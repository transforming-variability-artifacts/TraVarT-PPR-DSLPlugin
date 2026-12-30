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
 * Transforms UVL to PPR-DSL with the strategy ONE_WAY.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.PARTIAL_PRODUCT_ATTRIBUTE;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.PARTIAL_PRODUCT_DEFAULT_VALUE;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.PARTIAL_PRODUCT_DESCRIPTION;
import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.PARTIAL_PRODUCT_TYPE;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.jku.cps.travart.core.helpers.UVLTexts;
import at.jku.cps.travart.plugin.ppr.dsl.parser.ConstraintDefinitionWriter;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.NamedObject;
import at.sqi.ppr.model.product.Product;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.FeatureType;
import de.vill.model.Group;
import de.vill.model.Group.GroupType;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;

/**
 * Every feature becomes a part. One abstract complete product requires the parts
 * that are in every configuration. The rules are described in
 * <code>docs/UVLToPprDsl.md</code>.
 */
public class FeatureModelToPprDslTransformer {

	private static final Logger LOGGER = LogManager.getLogger();
	private static final String COMPLETE_PRODUCT = "_product";

	private final AssemblySequence asq = new AssemblySequence();
	private final List<Constraint> groupConstraints = new ArrayList<>();
	private int notAbstract = 0;
	private int lostTypes = 0;
	private int lostCardinalities = 0;

	public AssemblySequence transform(final FeatureModel model) {
		final Feature root = model.getRootFeature();
		definePartialProduct();
		createProducts(root);
		new ProductAttributes(asq).add(root);
		addCompleteProduct(root);
		final ConstraintDefinitionWriter writer = new ConstraintDefinitionWriter(asq.getProducts().keySet());
		groupConstraints.forEach(constraint -> addConstraint(constraint, writer));
		model.getConstraints().forEach(constraint -> addConstraint(constraint, writer));
		warnAboutLostElements();
		return asq;
	}

	private void definePartialProduct() {
		final NamedObject attribute = new NamedObject();
		attribute.setName(PARTIAL_PRODUCT_ATTRIBUTE);
		attribute.setDescription(PARTIAL_PRODUCT_DESCRIPTION);
		attribute.setDefaultValue(PARTIAL_PRODUCT_DEFAULT_VALUE);
		attribute.setType(PARTIAL_PRODUCT_TYPE);
		attribute.setEntityType(ProductAttributes.PRODUCT);
		asq.getDefinedAttributes().put(PARTIAL_PRODUCT_ATTRIBUTE, attribute);
		asq.getProductAttributes().put(PARTIAL_PRODUCT_ATTRIBUTE, attribute);
	}

	private Product createProducts(final Feature feature) {
		final Product product = new Product(feature.getFeatureName(), feature.getFeatureName());
		asq.getProducts().put(product.getId(), product);
		final NamedObject partial = new NamedObject(asq.getDefinedAttributes().get(PARTIAL_PRODUCT_ATTRIBUTE));
		partial.setValue("true");
		product.getAttributes().put(PARTIAL_PRODUCT_ATTRIBUTE, partial);
		product.setAbstract(TraVarTUtils.isAbstract(feature) && isAbstractPossible(feature));
		notAbstract += TraVarTUtils.isAbstract(feature) && !product.isAbstract() ? 1 : 0;
		lostTypes += feature.getFeatureType() == null || feature.getFeatureType() == FeatureType.BOOL ? 0 : 1;
		lostCardinalities += feature.getCardinality() == null ? 0 : 1;
		for (final Group group : feature.getChildren()) {
			addGroup(product, group);
		}
		return product;
	}

	/** An abstract product of the PPR-DSL is never used without an implementation. */
	private boolean isAbstractPossible(final Feature feature) {
		return !TraVarTUtils.hasChildren(feature) || feature.getChildren().stream().anyMatch(group -> lower(group) > 0);
	}

	private void addGroup(final Product parent, final Group group) {
		final List<Product> children = group.getFeatures().stream().map(this::createProducts).toList();
		children.forEach(child -> child.getImplementedProducts().add(parent));
		if (children.isEmpty()) {
			return;
		}
		final int lower = lower(group);
		final int upper = upper(group);
		if (lower == children.size() && lower <= upper) {
			parent.getRequires().addAll(children);
		} else if (lower <= upper && (upper == 1 || upper == children.size()) && lower <= 1) {
			if (upper == 1) {
				children.forEach(child -> children.stream().filter(other -> other != child)
						.forEach(other -> child.getExcludes().add(other)));
			}
			if (lower == 1 && !isOnlyGroupOfAbstract(parent, group)) {
				groupConstraints.add(new ImplicationConstraint(TraVarTUtils.createLiteral(parent.getId()), new OrConstraint(
						children.stream().map(child -> TraVarTUtils.createLiteral(child.getId())).toArray(Constraint[]::new))));
			}
		} else {
			groupConstraints.addAll(
					new GroupCardinality(parent.getId(), children.stream().map(Product::getId).toList(), lower, upper)
							.toConstraints());
		}
	}

	/** Then the parent already needs one of its implementations. */
	private boolean isOnlyGroupOfAbstract(final Product parent, final Group group) {
		return parent.isAbstract() && group.getParentFeature().getChildren().stream()
				.allMatch(other -> other == group || other.getFeatures().isEmpty());
	}

	private int lower(final Group group) {
		if (group.getFeatures().isEmpty()) {
			return 0;
		}
		return switch (group.GROUPTYPE) {
			case OPTIONAL -> 0;
			case MANDATORY -> group.getFeatures().size();
			case OR, ALTERNATIVE -> 1;
			case GROUP_CARDINALITY -> group.getCardinality().lower;
		};
	}

	private int upper(final Group group) {
		final int size = group.getFeatures().size();
		return switch (group.GROUPTYPE) {
			case ALTERNATIVE -> 1;
			case GROUP_CARDINALITY -> Math.min(group.getCardinality().upper, size);
			default -> size;
		};
	}

	private void addCompleteProduct(final Feature root) {
		String id = root.getFeatureName() + COMPLETE_PRODUCT;
		while (asq.getProducts().containsKey(id)) {
			id += COMPLETE_PRODUCT;
		}
		final Product complete = new Product(id, id);
		complete.setAbstract(true);
		addAlwaysNeeded(root, complete.getRequires());
		complete.getAttributes().put(PARTIAL_PRODUCT_ATTRIBUTE,
				new NamedObject(asq.getDefinedAttributes().get(PARTIAL_PRODUCT_ATTRIBUTE)));
		complete.getAttributes().get(PARTIAL_PRODUCT_ATTRIBUTE).setValue(PARTIAL_PRODUCT_DEFAULT_VALUE);
		asq.getProducts().put(id, complete);
	}

	private void addAlwaysNeeded(final Feature feature, final List<Product> needed) {
		needed.add(asq.getProducts().get(feature.getFeatureName()));
		feature.getChildren().stream().filter(group -> group.GROUPTYPE == GroupType.MANDATORY)
				.flatMap(group -> group.getFeatures().stream()).forEach(child -> addAlwaysNeeded(child, needed));
	}

	private void addConstraint(final Constraint constraint, final ConstraintDefinitionWriter writer) {
		if (addRequiresOrExcludes(constraint)) {
			return;
		}
		final Optional<String> definition = writer.write(constraint);
		if (definition.isEmpty()) {
			LOGGER.warn("The PPR-DSL cannot express {}, the constraint is left out and some wrong configurations are possible",
					UVLTexts.writeConstraint(constraint));
			return;
		}
		asq.getGlobalConstraints().add(new at.sqi.ppr.model.constraint.Constraint(
				"C" + (asq.getGlobalConstraints().size() + 1), definition.get()));
	}

	/** <code>A => B</code> and <code>A => !B</code> are attributes of the product A. */
	private boolean addRequiresOrExcludes(final Constraint constraint) {
		if (!(withoutParentheses(constraint) instanceof ImplicationConstraint implication)) {
			return false;
		}
		final Optional<Product> left = findProduct(implication.getLeft());
		final Constraint right = withoutParentheses(implication.getRight());
		final boolean isExcludes = right instanceof NotConstraint;
		final Optional<Product> other = findProduct(right instanceof NotConstraint not ? not.getContent() : right);
		if (left.isEmpty() || other.isEmpty() || left.equals(other)) {
			return false;
		}
		final List<Product> others = isExcludes ? left.get().getExcludes() : left.get().getRequires();
		if (!others.contains(other.get())) {
			others.add(other.get());
		}
		return true;
	}

	private Constraint withoutParentheses(final Constraint constraint) {
		return constraint instanceof ParenthesisConstraint parenthesis ? withoutParentheses(parenthesis.getContent())
				: constraint;
	}

	private Optional<Product> findProduct(final Constraint constraint) {
		return withoutParentheses(constraint) instanceof LiteralConstraint literal
				? Optional.ofNullable(asq.getProducts().get(TraVarTUtils.getLiteralName(literal)))
				: Optional.empty();
	}

	private void warnAboutLostElements() {
		if (notAbstract > 0) {
			LOGGER.warn("{} abstract features can be selected without a feature below them, they are not abstract in the PPR-DSL",
					notAbstract);
		}
		if (lostTypes > 0) {
			LOGGER.warn("The PPR-DSL has only products that are used or not, the types of {} features are lost", lostTypes);
		}
		if (lostCardinalities > 0) {
			LOGGER.warn("The PPR-DSL has no cardinalities of products, {} of them are lost", lostCardinalities);
		}
	}
}
