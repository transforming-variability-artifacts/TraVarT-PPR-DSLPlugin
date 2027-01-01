/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Creates the original UVL model from a PPR-DSL model with its metadata.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.core.factory.impl.CoreModelFactory;
import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.jku.cps.travart.core.helpers.UVLTexts;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.NamedObject;
import at.sqi.ppr.model.product.Product;
import de.vill.model.Attribute;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group;
import de.vill.model.Group.GroupType;
import de.vill.model.constraint.Constraint;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.logicng.formulas.FormulaFactory;

/**
 * If the PPR-DSL model was changed, it decides about the configurations: groups
 * and constraints that it does not have any more are removed, and new rules
 * become constraints.
 */
class UvlModelRestorer {

    private static final Logger LOGGER = LogManager.getLogger();

    /** Attributes that say nothing about the UVL model. */
    private static final Set<String> TECHNICAL = Set.of(
            DefaultPprDslTransformationProperties.PARTIAL_PRODUCT_ATTRIBUTE,
            UvlMetadata.FEATURE,
            UvlMetadata.GROUP,
            UvlMetadata.CONSTRAINTS);

    private final FormulaFactory factory = new FormulaFactory();
    private final AssemblySequence asq;
    private final UvlMetadata metadata;
    private final Collection<Product> parts;
    private final Map<String, Feature> features = new LinkedHashMap<>();
    private final Map<String, String> newNames = new HashMap<>();
    private final ConstraintTransformer constraints;

    UvlModelRestorer(final AssemblySequence asq) {
        this.asq = asq;
        metadata = new UvlMetadata(asq);
        parts = new ProductParts(asq).getParts();
        constraints = new ConstraintTransformer(
                asq, new HashSet<>(parts.stream().map(Product::getId).toList()));
    }

    /** Returns nothing if the model has no metadata, or something that a UVL model does not have. */
    Optional<FeatureModel> restore() throws NotSupportedVariabilityTypeException {
        final Optional<Product> root = metadata.findRoot();
        if (root.isEmpty()) {
            return Optional.empty();
        }
        final String prefix = findUnusedPrefix();
        final FeatureModel transformed = new PprDslToFeatureModelTransformer(prefix).createModel(asq, prefix);
        final Set<String> alwaysSelected =
                new HashSet<>(transformed.getFeatureMap().keySet());
        alwaysSelected.removeAll(parts.stream().map(Product::getId).toList());
        final boolean isRootInAll = new UvlRules(transformed, alwaysSelected, factory)
                .contains(TraVarTUtils.createLiteral(root.get().getId()));
        if (!isRootInAll
                || !asq.getProcesses().isEmpty()
                || !asq.getResources().isEmpty()
                || asq.getProducts().size() != parts.size() + 1) {
            LOGGER.warn(
                    "The model was written in UVL, but it has new processes, resources or complete products, "
                            + "or not every product needs {}. It is transformed like a model that was written in the PPR-DSL",
                    root.get().getId());
            return Optional.empty();
        }
        alwaysSelected.add(root.get().getId());
        return Optional.of(restore(root.get(), new UvlRules(transformed, alwaysSelected, factory)));
    }

    private String findUnusedPrefix() {
        String prefix = "#";
        for (final String name : asq.getProducts().keySet()) {
            while (name.startsWith(prefix)) {
                prefix += "#";
            }
        }
        return prefix;
    }

    private FeatureModel restore(final Product rootProduct, final UvlRules rules) {
        createFeatures();
        final FeatureModel model = CoreModelFactory.getInstance().create();
        features.values().forEach(feature -> TraVarTUtils.addFeature(model, feature));
        final Feature root = features.get(rootProduct.getId());
        TraVarTUtils.setRoot(model, root);
        createTree(root, rules);
        parts.forEach(this::updateFeature);
        final FeatureModel result = UVLTexts.addConstraints(model, metadata.readConstraints(rootProduct));
        result.getOwnConstraints().removeIf(constraint -> !isKept(constraint, rules));
        final UvlRules known = new UvlRules(result, Set.of(root.getFeatureName()), factory);
        rules.getRules().stream()
                .filter(rule -> !known.contains(rule))
                .forEach(rule -> TraVarTUtils.addOwnConstraint(result, rule));
        return result;
    }

    /** What the PPR-DSL cannot express is not in the rules, but it was not removed. */
    private boolean isKept(final Constraint constraint, final UvlRules rules) {
        return rules.contains(constraint) || !constraints.isPossible(constraint);
    }

    private void createFeatures() {
        final Map<String, Feature> originals = UVLTexts.readFeatures(parts.stream()
                .map(metadata::readFeature)
                .flatMap(Optional::stream)
                .toList());
        for (final Product part : parts) {
            final Feature feature = CoreModelFactory.getInstance().createFeature(part.getId());
            metadata.readFeature(part).map(originals::get).ifPresent(original -> {
                newNames.put(original.getFeatureName(), part.getId());
                feature.setFeatureType(original.getFeatureType());
                feature.setCardinality(original.getCardinality());
                original.getAttributes()
                        .forEach((key, attribute) ->
                                feature.getAttributes().put(key, new Attribute<>(key, attribute.getValue(), feature)));
            });
            features.put(part.getId(), feature);
        }
    }

    private void createTree(final Feature root, final UvlRules rules) {
        final Map<String, Map<Integer, Group>> groups = new HashMap<>();
        final Map<String, List<Feature>> optional = new HashMap<>();
        for (final Product part :
                parts.stream().sorted(Comparator.comparing(this::getPosition)).toList()) {
            final Feature feature = features.get(part.getId());
            final Optional<UvlGroup> group = metadata.readGroup(part).filter(UvlGroup::isValid);
            final List<String> above =
                    part.getImplementedProducts().stream().map(Product::getId).toList();
            final Optional<String> parent =
                    group.map(original -> newNames.get(original.parent())).filter(above::contains);
            if (feature == root) {
                continue;
            }
            if (parent.isPresent()) {
                groups.computeIfAbsent(parent.get(), name -> new TreeMap<>())
                        .computeIfAbsent(
                                group.get().number(), number -> group.get().create())
                        .getFeatures()
                        .add(feature);
            } else {
                // A new product, or it implements another one now
                optional.computeIfAbsent(
                                above.isEmpty() ? root.getFeatureName() : above.get(0), name -> new ArrayList<>())
                        .add(feature);
            }
        }
        for (final Feature parent : features.values()) {
            final String name = parent == root ? null : parent.getFeatureName();
            final List<Feature> others = optional.getOrDefault(parent.getFeatureName(), new ArrayList<>());
            groups.getOrDefault(parent.getFeatureName(), Map.of())
                    .values()
                    .forEach(group -> addGroup(parent, name, group, others, rules));
            if (!others.isEmpty()) {
                addGroup(parent, createGroup(GroupType.OPTIONAL, others));
            }
        }
    }

    /** New products are the last ones. */
    private int getPosition(final Product part) {
        return metadata.readGroup(part)
                .filter(UvlGroup::isValid)
                .map(UvlGroup::position)
                .orElse(Integer.MAX_VALUE);
    }

    /** Adds a group that still has the same rules. Otherwise, some features become optional. */
    private void addGroup(
            final Feature parent,
            final String parentName,
            final Group group,
            final List<Feature> others,
            final UvlRules rules) {
        final List<Feature> members = List.copyOf(group.getFeatures());
        if (isKept(parentName, group, rules)) {
            addGroup(parent, group);
        } else if (group.GROUPTYPE == GroupType.MANDATORY) {
            final List<Feature> mandatory = members.stream()
                    .filter(member -> isKept(parentName, createGroup(GroupType.MANDATORY, List.of(member)), rules))
                    .toList();
            if (!mandatory.isEmpty()) {
                addGroup(parent, createGroup(GroupType.MANDATORY, mandatory));
            }
            members.stream().filter(member -> !mandatory.contains(member)).forEach(others::add);
        } else if (isKept(parentName, createGroup(GroupType.OR, members), rules)) {
            addGroup(parent, createGroup(GroupType.OR, members));
        } else {
            others.addAll(members);
        }
    }

    private boolean isKept(final String parent, final Group group, final UvlRules rules) {
        return new GroupCardinality(parent, group).toConstraints().stream().allMatch(rule -> isKept(rule, rules));
    }

    private Group createGroup(final GroupType type, final List<Feature> members) {
        final Group group = new Group(type);
        members.forEach(group.getFeatures()::add);
        return group;
    }

    private void addGroup(final Feature parent, final Group group) {
        parent.addChildren(group);
        group.setParentFeature(parent);
        group.getFeatures().forEach(member -> member.setParentGroup(group));
    }

    private void updateFeature(final Product part) {
        final Feature feature = features.get(part.getId());
        // Some abstract features cannot be abstract in the PPR-DSL
        final boolean wasAbstract =
                TraVarTUtils.isAbstract(feature) && new FeatureModelToPprDslTransformer().isAbstractPossible(feature);
        if (part.isAbstract() != wasAbstract) {
            TraVarTUtils.setAbstract(feature, part.isAbstract());
        }
        final PprElement element = new PprElement(part);
        final PprKind<Product> products = new PprKinds(asq).getProducts();
        final ElementAttributes stored = new ElementAttributes(asq);
        feature.getAttributes()
                .values()
                .removeIf(attribute ->
                        stored.isStored(attribute, products) && !element.hasAttribute(attribute.getName()));
        for (final NamedObject attribute : part.getAttributes().values()) {
            if (!TECHNICAL.contains(attribute.getName()) && element.hasAttribute(attribute.getName())) {
                updateAttribute(feature, attribute, stored, products);
            }
        }
    }

    private void updateAttribute(
            final Feature feature,
            final NamedObject attribute,
            final ElementAttributes stored,
            final PprKind<Product> products) {
        final Attribute<?> original = feature.getAttributes().get(attribute.getName());
        final Object value = attribute.getValueObject();
        final boolean isChanged = original == null
                ? !value.equals(attribute.getDefaultValueObject())
                : stored.isStored(original, products) && !isSame(original.getValue(), value);
        if (!isChanged) {
            return;
        }
        if (value instanceof String text && (text.isEmpty() || text.contains("'"))) {
            LOGGER.warn(
                    "UVL cannot store the value \"{}\" of the attribute {} of {}, so it is not changed",
                    text,
                    attribute.getName(),
                    feature.getFeatureName());
            return;
        }
        TraVarTUtils.addAttribute(
                feature,
                attribute.getName(),
                value instanceof Double number && number == Math.rint(number) ? (Object) number.longValue() : value);
    }

    /** The PPR-DSL has only one type of numbers. */
    private boolean isSame(final Object value, final Object other) {
        return value instanceof Number number && other instanceof Number otherNumber
                ? number.doubleValue() == otherNumber.doubleValue()
                : value.equals(other);
    }
}
