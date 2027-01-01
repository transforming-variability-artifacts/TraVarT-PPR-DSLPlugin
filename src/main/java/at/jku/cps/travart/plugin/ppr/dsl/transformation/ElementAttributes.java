/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Transforms the attributes of UVL features to attributes of the PPR-DSL.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.core.transformation.DefaultModelTransformationProperties;
import at.sqi.ppr.dsl.reader.constants.DslAttributeConstants;
import at.sqi.ppr.dsl.reader.constants.DslConstants;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.NamedObject;
import at.sqi.ppr.model.product.Product;
import de.vill.model.Attribute;
import de.vill.model.Feature;
import de.vill.model.constraint.Constraint;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * A PPR-DSL model defines its attributes once for all products, processes or
 * resources. An element without a value keeps none, because the new definitions
 * have no default value.
 */
class ElementAttributes {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final String NUMBER = "Number";
    private static final String BOOLEAN = "Boolean";
    private static final String TEXT = "String";

    /** The PPR-DSL already uses these names. */
    private static final Set<String> USED = Set.of(
            DslAttributeConstants.NAME_ATTRIBUTE,
            DslAttributeConstants.ISABSTRACT_ATTRIBUTE,
            DslAttributeConstants.PARENTS,
            DslAttributeConstants.CHILDREN,
            DslAttributeConstants.IMPLEMENTS,
            DslAttributeConstants.REQUIRES,
            DslAttributeConstants.EXCLUDES,
            DslAttributeConstants.CONSTRAINTS,
            DefaultPprDslTransformationProperties.PARTIAL_PRODUCT_ATTRIBUTE);

    private static final Set<String> USED_BY_PROCESSES =
            Set.of(DslAttributeConstants.INPUTS, DslAttributeConstants.OUTPUTS, DslAttributeConstants.RESOURCES);
    private static final Set<String> TRANSFORMED_DIFFERENTLY = Set.of(
            DefaultModelTransformationProperties.ABSTRACT_ATTRIBUTE,
            DefaultModelTransformationProperties.EXTENDED_FEATURE_MODEL,
            PprMetadata.KEY,
            UvlMetadata.FEATURE,
            UvlMetadata.GROUP,
            UvlMetadata.CONSTRAINTS);

    private final AssemblySequence asq;
    private final PprKinds kinds;

    ElementAttributes(final AssemblySequence asq) {
        this.asq = asq;
        kinds = new PprKinds(asq);
    }

    /** Marks a product as a part or as a complete product. */
    void setPartial(final Product product, final boolean isPartial) {
        setText(
                product,
                DefaultPprDslTransformationProperties.PARTIAL_PRODUCT_ATTRIBUTE,
                String.valueOf(isPartial),
                DefaultPprDslTransformationProperties.PARTIAL_PRODUCT_DESCRIPTION,
                DefaultPprDslTransformationProperties.PARTIAL_PRODUCT_DEFAULT_VALUE);
    }

    /** Sets an attribute. If it is not defined yet, the description and the default value are used. */
    void setText(
            final Product product,
            final String name,
            final String value,
            final String description,
            final String defaultValue) {
        final NamedObject definition = asq.getDefinedAttributes().computeIfAbsent(name, key -> {
            final NamedObject attribute = define(key, TEXT, kinds.getProducts());
            attribute.setDescription(description);
            attribute.setDefaultValue(defaultValue);
            return attribute;
        });
        final NamedObject attribute = new NamedObject(definition);
        attribute.setValue(value);
        product.getAttributes().put(name, attribute);
    }

    /** Adds the attributes of the features to their elements, except for the ignored ones. */
    void addAll(final Collection<Feature> features, final Predicate<Attribute<?>> isIgnored) {
        final Set<String> lost = new TreeSet<>();
        for (final Feature feature : features) {
            kinds.findKind(feature.getFeatureName())
                    .ifPresent(
                            kind -> addAttributes(feature, kind, isIgnored.or(this::isTransformedDifferently), lost));
        }
        if (!lost.isEmpty()) {
            LOGGER.warn("The PPR-DSL cannot store the attributes {}, they are lost", lost);
        }
    }

    private void addAttributes(
            final Feature feature,
            final PprKind<?> kind,
            final Predicate<Attribute<?>> isIgnored,
            final Set<String> lost) {
        final Map<String, NamedObject> attributes =
                kind.describe(feature.getFeatureName()).attributes();
        for (final Attribute<?> attribute : feature.getAttributes().values()) {
            if (isIgnored.test(attribute)) {
                continue;
            }
            if (isPossible(attribute, kind)) {
                final NamedObject value = new NamedObject(kind.definitions().get(attribute.getName()));
                value.setValue(
                        attribute.getValue() instanceof Number number
                                ? (Object) number.doubleValue()
                                : attribute.getValue());
                attributes.put(attribute.getName(), value);
            } else {
                lost.add(attribute.getName());
            }
        }
    }

    private boolean isPossible(final Attribute<?> attribute, final PprKind<?> kind) {
        if (!isWritable(attribute, kind)) {
            return false;
        }
        // The first feature with the attribute decides its type
        asq.getDefinedAttributes()
                .computeIfAbsent(attribute.getName(), name -> define(name, typeOf(attribute.getValue()), kind));
        return isStored(attribute, kind);
    }

    /** Returns whether the elements of the model have this attribute with the same type. */
    boolean isStored(final Attribute<?> attribute, final PprKind<?> kind) {
        return isWritable(attribute, kind)
                && kind.definitions().containsKey(attribute.getName())
                && typeOf(attribute.getValue()).equals(typeOf(kind.definitions().get(attribute.getName())));
    }

    private boolean isWritable(final Attribute<?> attribute, final PprKind<?> kind) {
        final Object value = attribute.getValue();
        return !USED.contains(attribute.getName())
                && !(DslConstants.PROCESS_ENTITY.equals(kind.name()) && USED_BY_PROCESSES.contains(attribute.getName()))
                && !attribute.getName().matches(".*[:\"{}\\[\\]].*")
                && (value instanceof Number
                        || value instanceof Boolean
                        || value instanceof String text && !text.contains("\"") && !text.contains("\n"));
    }

    private boolean isTransformedDifferently(final Attribute<?> attribute) {
        return TRANSFORMED_DIFFERENTLY.contains(attribute.getName())
                || attribute.getName().matches(PprMetadata.KEY + "\\d+")
                || attribute.getValue() instanceof Constraint
                || attribute.getValue() instanceof Collection<?> values
                        && values.stream().allMatch(Constraint.class::isInstance);
    }

    private String typeOf(final Object value) {
        return value instanceof Number ? NUMBER : value instanceof Boolean ? BOOLEAN : TEXT;
    }

    /** The PPR-DSL allows any text as a type, but the default value has the right class. */
    private String typeOf(final NamedObject definition) {
        return definition.getDefaultValueObject() == null
                ? definition.getType()
                : typeOf(definition.getDefaultValueObject());
    }

    private NamedObject define(final String name, final String type, final PprKind<?> kind) {
        final NamedObject definition = new NamedObject();
        definition.setName(name);
        definition.setType(type);
        definition.setEntityType(kind.name());
        kind.definitions().put(name, definition);
        return definition;
    }
}
