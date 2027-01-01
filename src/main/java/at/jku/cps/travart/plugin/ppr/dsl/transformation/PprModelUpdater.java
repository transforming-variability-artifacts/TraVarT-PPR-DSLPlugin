/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Transfers the changes of a UVL model to the original PPR-DSL model.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.jku.cps.travart.plugin.ppr.dsl.exception.ParserException;
import at.jku.cps.travart.plugin.ppr.dsl.parser.ConstraintDefinitionParser;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.NamedObject;
import at.sqi.ppr.model.process.Process;
import at.sqi.ppr.model.product.Product;
import de.vill.model.Attribute;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group.GroupType;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.OrConstraint;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.logicng.formulas.FormulaFactory;

/**
 * The original model is transformed to UVL again. What this result says about
 * the configurations, but the given model does not, is removed. What only the
 * given model says is added. Without changes, the original model stays as it
 * is.
 */
class PprModelUpdater {

    private static final Logger LOGGER = LogManager.getLogger();

    private final FormulaFactory factory = new FormulaFactory();
    private final AssemblySequence asq;
    private final FeatureModel model;
    private final PprKinds kinds;
    private final ElementAttributes attributes;
    private final Set<String> alwaysSelected;
    private final UvlRules rules;

    PprModelUpdater(final AssemblySequence asq, final FeatureModel model) {
        this.asq = asq;
        this.model = model;
        kinds = new PprKinds(asq);
        attributes = new ElementAttributes(asq);
        alwaysSelected = findAlwaysSelected();
        rules = new UvlRules(model, alwaysSelected, factory);
    }

    /** The root, and the features above all products, processes and resources. */
    private Set<String> findAlwaysSelected() {
        final PprMetadata metadata = new PprMetadata(model);
        final Set<String> names = new HashSet<>();
        names.add(model.getRootFeature().getFeatureName());
        Stream.of(
                        DefaultPprDslTransformationProperties.PRODUCT_ROOT,
                        DefaultPprDslTransformationProperties.PROCESS_ROOT,
                        DefaultPprDslTransformationProperties.RESOURCE_ROOT)
                .filter(name -> model.getFeatureMap().containsKey(name)
                        && metadata.read(model.getFeatureMap().get(name)).isEmpty())
                .forEach(names::add);
        return names;
    }

    void update() throws NotSupportedVariabilityTypeException {
        createNewElements();
        // Otherwise, a new product is seen as a complete product
        updateParts();
        removeRelations();
        addImplemented();
        updateAbstract();
        updateParts();
        addRules();
        updateAttributes();
        new FeatureProperties(model).warnAboutLostOnes();
    }

    private Collection<Feature> getElements() {
        return model.getFeatureMap().values().stream()
                .filter(feature -> !alwaysSelected.contains(feature.getFeatureName()))
                .toList();
    }

    private boolean isElement(final String name) {
        return model.getFeatureMap().containsKey(name) && !alwaysSelected.contains(name);
    }

    /** Returns the kind of an element that exists. */
    private PprKind<?> getKind(final String name) {
        return kinds.findKind(name).orElseThrow();
    }

    private void createNewElements() throws NotSupportedVariabilityTypeException {
        final PprMetadata metadata = new PprMetadata(model);
        for (final Feature feature : getElements()) {
            if (metadata.read(feature).isEmpty()) {
                final PprKind<?> kind = findKindOfPosition(feature);
                if (kind.contains(feature.getFeatureName())) {
                    throw new NotSupportedVariabilityTypeException("Cannot transform the model, because the name \""
                            + feature.getFeatureName() + "\" is used twice");
                }
                kind.create(feature.getFeatureName(), feature.getFeatureName());
            }
        }
    }

    /** A new feature has the kind of the features around it. */
    private PprKind<?> findKindOfPosition(final Feature feature) {
        final String name = feature.getFeatureName();
        if (alwaysSelected.contains(name)) {
            return switch (name) {
                case DefaultPprDslTransformationProperties.PROCESS_ROOT -> kinds.getProcesses();
                case DefaultPprDslTransformationProperties.RESOURCE_ROOT -> kinds.getResources();
                default -> kinds.getProducts();
            };
        }
        return findKindOfPosition(TraVarTUtils.getParentFeature(feature));
    }

    private UvlRules transformAgain() throws NotSupportedVariabilityTypeException {
        return new UvlRules(
                new PprDslToFeatureModelTransformer()
                        .createModel(asq, model.getRootFeature().getFeatureName()),
                alwaysSelected,
                factory);
    }

    private void removeRelations() throws NotSupportedVariabilityTypeException {
        removeConstraints();
        removeChildren();
        for (final Feature feature : getElements()) {
            final String name = feature.getFeatureName();
            getKind(name).keepRequirements(name, other -> !isElement(other) || isRequired(name, other));
            getKind(name).keepExcluded(name, other -> !isElement(other) || rules.contains(excludes(name, other)));
        }
        for (final Process process : asq.getProcesses().values()) {
            asq.getInputProductProcessRelations()
                    .removeIf(input -> input.getProcess() == process
                            && !isKept(process, input.getProduct().getId()));
            process.getInputProductProcessRelations()
                    .values()
                    .removeIf(input -> !isKept(process, input.getProduct().getId()));
            asq.getResourceProcessRelations()
                    .removeIf(resource -> resource.getProcess() == process
                            && !isKept(process, resource.getResource().getId()));
            process.getResourceProcessRelations()
                    .values()
                    .removeIf(
                            resource -> !isKept(process, resource.getResource().getId()));
        }
        updateParts();
        for (final Product common : new ProductParts(asq).getCommonProducts()) {
            common.getRequires()
                    .removeIf(part -> isElement(part.getId())
                            && !isInAll(model.getFeatureMap().get(part.getId())));
        }
        // A constraint about a complete product depends on the parts that it requires
        removeConstraints();
    }

    private boolean isKept(final Process process, final String other) {
        return !isElement(other) || isRequired(process.getId(), other);
    }

    /** The feature is below the other one, or a rule says that it needs it. */
    private boolean isRequired(final String name, final String other) {
        return rules.containsRequires(name, other)
                || isBelow(
                        model.getFeatureMap().get(name), model.getFeatureMap().get(other));
    }

    private boolean isBelow(final Feature feature, final Feature other) {
        return TraVarTUtils.hasParentFeature(feature)
                && (TraVarTUtils.getParentFeature(feature).equals(other)
                        || isBelow(TraVarTUtils.getParentFeature(feature), other));
    }

    private Constraint excludes(final String name, final String other) {
        return new ImplicationConstraint(
                TraVarTUtils.createLiteral(name), new NotConstraint(TraVarTUtils.createLiteral(other)));
    }

    /** Most children are only a list of parts. Only some of them say where the feature is. */
    private void removeChildren() throws NotSupportedVariabilityTypeException {
        final UvlRules original = transformAgain();
        for (final Feature feature : getElements()) {
            final String name = feature.getFeatureName();
            getKind(name)
                    .keepChildren(
                            name,
                            child -> !isElement(child)
                                    || !original.containsRequires(child, name)
                                    || isRequired(child, name));
        }
    }

    private boolean isInAll(final Feature feature) {
        if (alwaysSelected.contains(feature.getFeatureName())
                || rules.contains(TraVarTUtils.createLiteral(feature.getFeatureName()))) {
            return true;
        }
        final Feature parent = TraVarTUtils.getParentFeature(feature);
        return isInAll(parent)
                && (TraVarTUtils.isInGroup(feature, GroupType.MANDATORY)
                        || rules.containsRequires(parent.getFeatureName(), feature.getFeatureName()));
    }

    private void removeConstraints() {
        final ConstraintDefinitionParser parser = new ConstraintDefinitionParser(model, asq);
        asq.getGlobalConstraints().removeIf(constraint -> {
            try {
                return !rules.contains(parser.parse(constraint.getDefinition()));
            } catch (final ParserException e) {
                LOGGER.warn(
                        "The constraint {} uses an element that is no feature any more, so it is removed",
                        constraint.getId());
                return true;
            }
        });
    }

    /** A feature that was moved implements the one above it. */
    private void addImplemented() throws NotSupportedVariabilityTypeException {
        final UvlRules known = transformAgain();
        for (final Feature feature : getElements()) {
            final String name = feature.getFeatureName();
            final String parent = TraVarTUtils.getParentFeature(feature).getFeatureName();
            // Without a cycle. Then the feature requires the one above it
            if (isElement(parent)
                    && getKind(name).contains(parent)
                    && !known.containsRequires(name, parent)
                    && !isImplementedBy(name, parent)) {
                getKind(name).addImplemented(name, parent);
            }
        }
    }

    private boolean isImplementedBy(final String name, final String other) {
        return getKind(other).describe(other).implemented().stream()
                .anyMatch(implemented -> implemented.equals(name) || isImplementedBy(name, implemented));
    }

    private void updateAbstract() {
        int notAbstract = 0;
        for (final Feature feature : getElements()) {
            final boolean isPossible = isAbstractPossible(feature);
            getKind(feature.getFeatureName())
                    .setAbstract(feature.getFeatureName(), TraVarTUtils.isAbstract(feature) && isPossible);
            notAbstract += TraVarTUtils.isAbstract(feature) && !isPossible ? 1 : 0;
        }
        if (notAbstract > 0) {
            LOGGER.warn(FeatureModelToPprDslTransformer.ABSTRACT_IS_LOST, notAbstract);
        }
    }

    /** An abstract element of the PPR-DSL is never used without an implementation. */
    private boolean isAbstractPossible(final Feature feature) {
        final String name = feature.getFeatureName();
        final List<String> implementations = getElements().stream()
                .map(Feature::getFeatureName)
                .filter(other -> getKind(other).describe(other).implemented().contains(name))
                .toList();
        if (implementations.isEmpty()
                || feature.getChildren().stream()
                        .anyMatch(group -> new GroupCardinality(name, group).getLower() > 0
                                && group.getFeatures().stream()
                                        .map(Feature::getFeatureName)
                                        .allMatch(implementations::contains))) {
            return true;
        }
        final Optional<Constraint> oneOfThem = implementations.stream()
                .<Constraint>map(TraVarTUtils::createLiteral)
                .reduce(OrConstraint::new);
        return rules.contains(new ImplicationConstraint(TraVarTUtils.createLiteral(name), oneOfThem.get()));
    }

    /** Every feature needs a product that is a part, a complete product is no feature. */
    private void updateParts() {
        final Collection<Product> parts = new ProductParts(asq).getParts();
        getElements().stream()
                .map(Feature::getFeatureName)
                .filter(name -> getKind(name) == kinds.getProducts())
                .map(asq.getProducts()::get)
                .filter(product -> !parts.contains(product))
                .forEach(product -> attributes.setPartial(product, true));
    }

    private void addRules() throws NotSupportedVariabilityTypeException {
        final UvlRules known = transformAgain();
        final ConstraintTransformer transformer = new ConstraintTransformer(
                asq,
                new HashSet<>(
                        getElements().stream().map(Feature::getFeatureName).toList()));
        rules.getRules().stream().filter(rule -> !known.contains(rule)).forEach(transformer::add);
    }

    /** The visibility of a process is created from its other properties. */
    private boolean isVisibility(final Attribute<?> attribute) {
        return attribute.getName().equals(DefaultPprDslTransformationProperties.VISIBILITY)
                && getKind(attribute.getFeature().getFeatureName()) == kinds.getProcesses();
    }

    private void updateAttributes() {
        for (final Feature feature : getElements()) {
            final NamedObject deltaFile = getKind(feature.getFeatureName())
                    .describe(feature.getFeatureName())
                    .attributes()
                    .get(DefaultPprDslTransformationProperties.DELTA_FILE);
            if (deltaFile != null
                    && !feature.getAttributes().containsKey(DefaultPprDslTransformationProperties.DELTA_FILE)) {
                deltaFile.setValue(deltaFile.getDefaultValueObject());
            }
        }
        attributes.addAll(getElements(), this::isVisibility);
    }
}
