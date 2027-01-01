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

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.product.Product;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group;
import de.vill.model.Group.GroupType;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.OrConstraint;
import java.util.ArrayList;
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Every feature becomes a part. One abstract complete product requires the parts
 * that are in every configuration. The rules are described in
 * <code>docs/UVLToPprDsl.md</code>.
 */
public class FeatureModelToPprDslTransformer {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final String COMPLETE_PRODUCT = "_product";

    static final String ABSTRACT_IS_LOST =
            "{} abstract features can be selected without a feature below them, they are not abstract in the PPR-DSL";

    private final AssemblySequence asq = new AssemblySequence();
    private final ElementAttributes attributes = new ElementAttributes(asq);
    private final List<Constraint> groupConstraints = new ArrayList<>();
    private int notAbstract = 0;

    /** Transforms a UVL model with the strategy ONE_WAY. */
    public AssemblySequence transform(final FeatureModel model) {
        final Feature root = model.getRootFeature();
        createProducts(root);
        attributes.addAll(model.getFeatureMap().values(), attribute -> false);
        addCompleteProduct(root);
        final ConstraintTransformer constraints =
                new ConstraintTransformer(asq, model.getFeatureMap().keySet());
        groupConstraints.forEach(constraints::add);
        model.getConstraints().forEach(constraints::add);
        if (notAbstract > 0) {
            LOGGER.warn(ABSTRACT_IS_LOST, notAbstract);
        }
        new FeatureProperties(model).warnAboutLostOnes();
        return asq;
    }

    private Product createProducts(final Feature feature) {
        final Product product = new Product(feature.getFeatureName(), feature.getFeatureName());
        asq.getProducts().put(product.getId(), product);
        attributes.setPartial(product, true);
        product.setAbstract(TraVarTUtils.isAbstract(feature) && isAbstractPossible(feature));
        notAbstract += TraVarTUtils.isAbstract(feature) && !product.isAbstract() ? 1 : 0;
        for (final Group group : feature.getChildren()) {
            addGroup(product, group);
        }
        return product;
    }

    /** An abstract product of the PPR-DSL is never used without an implementation. */
    boolean isAbstractPossible(final Feature feature) {
        return !TraVarTUtils.hasChildren(feature)
                || feature.getChildren().stream().anyMatch(group -> new GroupCardinality(null, group).getLower() > 0);
    }

    private void addGroup(final Product parent, final Group group) {
        final List<Product> children =
                group.getFeatures().stream().map(this::createProducts).toList();
        children.forEach(child -> child.getImplementedProducts().add(parent));
        if (children.isEmpty()) {
            return;
        }
        final GroupCardinality cardinality = new GroupCardinality(parent.getId(), group);
        final int lower = cardinality.getLower();
        final int upper = cardinality.getUpper();
        if (lower == children.size() && lower <= upper) {
            parent.getRequires().addAll(children);
        } else if (lower <= upper && (upper == 1 || upper == children.size()) && lower <= 1) {
            if (upper == 1) {
                children.forEach(child -> children.stream()
                        .filter(other -> other != child)
                        .forEach(other -> child.getExcludes().add(other)));
            }
            if (lower == 1 && !isOnlyGroupOfAbstract(parent, group)) {
                groupConstraints.add(new ImplicationConstraint(
                        TraVarTUtils.createLiteral(parent.getId()),
                        new OrConstraint(children.stream()
                                .map(child -> TraVarTUtils.createLiteral(child.getId()))
                                .toArray(Constraint[]::new))));
            }
        } else {
            groupConstraints.addAll(cardinality.toConstraints());
        }
    }

    /** Then the parent already needs one of its implementations. */
    private boolean isOnlyGroupOfAbstract(final Product parent, final Group group) {
        return parent.isAbstract()
                && group.getParentFeature().getChildren().stream()
                        .allMatch(other -> other == group || other.getFeatures().isEmpty());
    }

    private void addCompleteProduct(final Feature root) {
        String id = root.getFeatureName() + COMPLETE_PRODUCT;
        while (asq.getProducts().containsKey(id)) {
            id += COMPLETE_PRODUCT;
        }
        final Product complete = new Product(id, id);
        complete.setAbstract(true);
        addAlwaysNeeded(root, complete.getRequires());
        attributes.setPartial(complete, false);
        asq.getProducts().put(id, complete);
    }

    private void addAlwaysNeeded(final Feature feature, final List<Product> needed) {
        needed.add(asq.getProducts().get(feature.getFeatureName()));
        feature.getChildren().stream()
                .filter(group -> group.GROUPTYPE == GroupType.MANDATORY)
                .flatMap(group -> group.getFeatures().stream())
                .forEach(child -> addAlwaysNeeded(child, needed));
    }
}
