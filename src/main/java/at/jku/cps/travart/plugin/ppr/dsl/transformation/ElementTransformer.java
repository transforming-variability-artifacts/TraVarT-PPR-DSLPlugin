/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Transforms the elements of one kind to UVL.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import static at.jku.cps.travart.plugin.ppr.dsl.transformation.DefaultPprDslTransformationProperties.DELTA_FILE;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.core.factory.impl.CoreModelFactory;
import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group.GroupType;
import de.vill.model.constraint.Constraint;
import java.util.List;

/**
 * Creates one feature for each element of a kind, e.g., for each resource. All
 * features are below a common abstract feature. A subclass adds what is special
 * about its kind.
 */
class ElementTransformer {

    protected final CoreModelFactory factory = CoreModelFactory.getInstance();
    protected final FeatureModel model;

    private final String rootName;
    private final List<PprElement> elements;

    /**
     * @param model    the feature model to which the features are added
     * @param rootName the name of the common feature
     * @param elements the elements that become features
     */
    ElementTransformer(final FeatureModel model, final String rootName, final List<PprElement> elements) {
        this.model = model;
        this.rootName = rootName;
        this.elements = elements;
    }

    void transform() throws NotSupportedVariabilityTypeException {
        createFeatures();
        elements.forEach(this::deriveParent);
        refineTree();
        elements.stream().filter(PprElement::isAbstract).forEach(this::requireImplementation);
        elements.forEach(this::createConstraints);
    }

    private void createFeatures() throws NotSupportedVariabilityTypeException {
        final Feature root = createFeature(rootName);
        TraVarTUtils.setAbstract(root, true);
        TraVarTUtils.setGroup(model, root, TraVarTUtils.getRoot(model), GroupType.MANDATORY);
        TraVarTUtils.addFeature(model, root);
        for (final PprElement element : elements) {
            final Feature feature = createFeature(element.id());
            if (element.isAbstract()) {
                TraVarTUtils.setAbstract(feature, true);
            }
            // The library adds the attribute to every element, and UVL has no empty texts
            if (element.hasAttribute(DELTA_FILE) && !"".equals(element.attributeValue(DELTA_FILE))) {
                TraVarTUtils.addAttribute(feature, DELTA_FILE, element.attributeValue(DELTA_FILE));
            }
            addAttributes(feature, element);
            TraVarTUtils.addFeature(model, feature);
            TraVarTUtils.setGroup(model, feature, root, GroupType.OPTIONAL);
        }
    }

    private Feature createFeature(final String name) throws NotSupportedVariabilityTypeException {
        if (getFeature(name) != null) {
            throw new NotSupportedVariabilityTypeException(
                    "Cannot transform the model, because the name \"" + name + "\" is used twice");
        }
        return factory.createFeature(name);
    }

    /** Adds the attributes that only this kind has. */
    protected void addAttributes(final Feature feature, final PprElement element) {
        // Nothing by default
    }

    /** An element that implements exactly one other element is placed below it. */
    private void deriveParent(final PprElement element) {
        if (element.implemented().size() == 1) {
            TraVarTUtils.setGroup(
                    model,
                    getFeature(element.id()),
                    getFeature(element.implemented().get(0)),
                    GroupType.OPTIONAL);
        }
    }

    /** Adds what only this kind says about the tree. */
    protected void refineTree() {
        // Nothing by default
    }

    /**
     * An abstract element only describes what its implementations have in common, so
     * it is never used without one of them.
     */
    private void requireImplementation(final PprElement element) {
        final Feature feature = getFeature(element.id());
        final List<Feature> implementations = elements.stream()
                .filter(other -> other.implemented().contains(element.id()))
                .map(other -> getFeature(other.id()))
                .toList();
        final List<Feature> below = implementations.stream()
                .filter(implementation -> TraVarTUtils.isParentOf(implementation, feature))
                .toList();
        if (implementations.isEmpty()
                || below.stream().anyMatch(child -> TraVarTUtils.isInGroup(child, GroupType.MANDATORY))) {
            return;
        }
        if (below.size() == implementations.size()) {
            below.forEach(child -> TraVarTUtils.setGroup(model, child, feature, GroupType.OR));
        } else {
            // Some implementations are not below the element, because they implement several
            implementations.stream()
                    .<Constraint>map(other -> factory.createLiteralConstraint(other.getFeatureName()))
                    .reduce(factory::createOrConstraint)
                    .ifPresent(any -> TraVarTUtils.addOwnConstraint(
                            model,
                            factory.createImplicationConstraint(factory.createLiteralConstraint(element.id()), any)));
        }
    }

    private void createConstraints(final PprElement element) {
        // Nothing to add for the one that is the parent
        element.implemented().forEach(implemented -> addRequires(element.id(), implemented));
        element.required().forEach(required -> addRequires(element.id(), required));
        addRequirements(element);
        element.excluded().forEach(excluded -> addExcludes(element.id(), excluded));
    }

    /** Adds what only this kind requires. */
    protected void addRequirements(final PprElement element) {
        // Nothing by default
    }

    /** Adds no constraint if the feature does not exist, or if the tree already says it. */
    protected final void addRequires(final String name, final String requiredName) {
        final Feature required = getFeature(requiredName);
        if (required != null && !TraVarTUtils.isParentOf(getFeature(name), required)) {
            TraVarTUtils.addOwnConstraint(
                    model,
                    factory.createImplicationConstraint(
                            factory.createLiteralConstraint(name), factory.createLiteralConstraint(requiredName)));
        }
    }

    private void addExcludes(final String name, final String excludedName) {
        if (getFeature(excludedName) != null) {
            TraVarTUtils.addOwnConstraint(
                    model,
                    factory.createImplicationConstraint(
                            factory.createLiteralConstraint(name),
                            factory.createNotConstraint(factory.createLiteralConstraint(excludedName))));
        }
    }

    protected final Feature getFeature(final String name) {
        return model.getFeatureMap().get(name);
    }
}
