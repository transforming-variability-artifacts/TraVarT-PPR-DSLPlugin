/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Creates a PPR-DSL model from the metadata of a UVL model.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.sqi.ppr.dsl.reader.DslEntity;
import at.sqi.ppr.dsl.reader.constants.DslAttributeConstants;
import at.sqi.ppr.dsl.reader.constants.DslConstants;
import at.sqi.ppr.dsl.reader.entityParsers.ConstraintParser;
import at.sqi.ppr.dsl.reader.entityParsers.NamedObjectParser;
import at.sqi.ppr.dsl.reader.entityParsers.ProcessParser;
import at.sqi.ppr.dsl.reader.entityParsers.ProductParser;
import at.sqi.ppr.dsl.reader.entityParsers.ResourceParser;
import at.sqi.ppr.dsl.reader.entityReaders.EntityReader;
import at.sqi.ppr.dsl.reader.exceptions.DslParsingException;
import at.sqi.ppr.dsl.reader.exceptions.DslTypeException;
import at.sqi.ppr.dsl.reader.objectReaders.DslAttributeValue;
import at.sqi.ppr.dsl.reader.objectReaders.DslListAttribute;
import at.sqi.ppr.dsl.reader.objectReaders.DslObjectAttribute;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.NamedObject;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The model has all elements that still exist as a feature. Relations to deleted
 * features are left out.
 */
class PprMetadataReader {

    private static final Logger LOGGER = LogManager.getLogger();

    private static final String ALL_KINDS = "all";
    private static final Set<String> SAME_KIND = Set.of(
            DslAttributeConstants.IMPLEMENTS,
            DslAttributeConstants.REQUIRES,
            DslAttributeConstants.EXCLUDES,
            DslAttributeConstants.CHILDREN);

    private final AssemblySequence asq = new AssemblySequence();
    private final Map<String, PprKind<?>> kinds = new HashMap<>();
    private final Map<String, List<DslEntity>> entities = new LinkedHashMap<>();
    private final FeatureModel model;

    PprMetadataReader(final FeatureModel model) {
        this.model = model;
        new PprKinds(asq).getAll().forEach(kind -> kinds.put(kind.name(), kind));
        // An element can only be read after the ones that it uses
        List.of(
                        DslConstants.ATTRIBUTE_ENTITY,
                        DslConstants.PRODUCT_ENTITY,
                        DslConstants.RESOURCE_ENTITY,
                        DslConstants.PROCESS_ENTITY,
                        DslConstants.CONSTRAINT_ENTITY)
                .forEach(kind -> entities.put(kind, new ArrayList<>()));
    }

    AssemblySequence read() throws NotSupportedVariabilityTypeException {
        readTexts();
        try {
            for (final Map.Entry<String, List<DslEntity>> kind : entities.entrySet()) {
                for (final DslEntity entity : kind.getValue()) {
                    create(entity);
                }
            }
        } catch (final DslTypeException | ClassCastException e) {
            // The library throws a ClassCastException for a value of the wrong type
            throw new NotSupportedVariabilityTypeException(e);
        }
        return asq;
    }

    private void readTexts() throws NotSupportedVariabilityTypeException {
        final PprMetadata metadata = new PprMetadata(model);
        for (final Feature feature : model.getFeatureMap().values()) {
            final String text = metadata.read(feature).orElse("");
            if (!text.isEmpty()) {
                final DslEntity entity = parse(text);
                // The feature can have a new name
                entity.setId(feature.getFeatureName());
                add(entity);
            }
        }
        for (final String text : metadata.readOthers()) {
            add(parse(text));
        }
    }

    private DslEntity parse(final String text) throws NotSupportedVariabilityTypeException {
        final EntityReader reader = new EntityReader();
        try {
            reader.handleLine(text, 1);
        } catch (final DslParsingException e) {
            throw new NotSupportedVariabilityTypeException(e);
        }
        if (!reader.isFinished() || !entities.containsKey(reader.getDslEntity().getType())) {
            throw new NotSupportedVariabilityTypeException("Cannot read the metadata \"" + text + "\"");
        }
        return reader.getDslEntity();
    }

    private void add(final DslEntity entity) throws NotSupportedVariabilityTypeException {
        entities.get(entity.getType()).add(entity);
        final PprKind<?> kind = kinds.get(entity.getType());
        if (kind != null) {
            if (kind.contains(entity.getId())) {
                throw new NotSupportedVariabilityTypeException(
                        "Cannot transform the model, because the name \"" + entity.getId() + "\" is used twice");
            }
            kind.create(entity.getId(), null);
        }
    }

    private void create(final DslEntity entity) throws DslTypeException {
        if (kinds.containsKey(entity.getType())) {
            // Without properties, it is only used, but not defined
            if (!entity.getData().getKeys().isEmpty()) {
                createElement(entity);
            }
        } else if (DslConstants.ATTRIBUTE_ENTITY.equals(entity.getType())) {
            final NamedObject attribute = new NamedObjectParser().parseNamedObject(entity);
            asq.getDefinedAttributes().put(attribute.getName(), attribute);
            kinds.values().stream()
                    .filter(kind -> Set.of(kind.name(), ALL_KINDS).contains(attribute.getEntityType()))
                    .forEach(kind -> kind.definitions().put(attribute.getName(), attribute));
        } else {
            asq.getGlobalConstraints().add(new ConstraintParser().parseConstraint(entity));
        }
    }

    private void createElement(final DslEntity entity) throws DslTypeException {
        final DslObjectAttribute data = new DslObjectAttribute();
        for (final String key : entity.getData().getKeys()) {
            final DslAttributeValue value = withoutDeleted(entity, key);
            if (DslAttributeConstants.CHILDREN.equals(key)) {
                // The library accepts some children only if they are defined later
                ((List<?>) value.getAtom())
                        .forEach(child -> kinds.get(entity.getType())
                                .addChild(
                                        entity.getId(),
                                        ((DslAttributeValue) child).getAtom().toString()));
            } else {
                data.addValue(key, value);
            }
        }
        entity.setData(data);
        switch (entity.getType()) {
            case DslConstants.PRODUCT_ENTITY -> new ProductParser(asq).getProduct(entity);
            case DslConstants.RESOURCE_ENTITY -> new ResourceParser(asq).getResource(entity);
            default -> new ProcessParser(asq).getProcess(entity);
        }
    }

    private DslAttributeValue withoutDeleted(final DslEntity entity, final String key) {
        final DslAttributeValue value = entity.getData().getValue(key);
        final boolean isRelation = SAME_KIND.contains(key)
                || DslConstants.PROCESS_ENTITY.equals(entity.getType())
                        && Set.of(
                                        DslAttributeConstants.INPUTS,
                                        DslAttributeConstants.OUTPUTS,
                                        DslAttributeConstants.RESOURCES)
                                .contains(key);
        if (!isRelation) {
            return value;
        }
        final DslListAttribute others = new DslListAttribute();
        for (final Object other : (List<?>) value.getAtom()) {
            if (exists(entity.getType(), key, (DslAttributeValue) other)) {
                others.addValue((DslAttributeValue) other);
            } else {
                LOGGER.warn("An element in {} of {} is no feature any more, so it is removed", key, entity.getId());
            }
        }
        return others;
    }

    private boolean exists(final String kind, final String key, final DslAttributeValue other) {
        return switch (key) {
            case DslAttributeConstants.INPUTS -> isProduct(other);
            // An output has a name, { "O1": { productId: "Truck" } }
            case DslAttributeConstants.OUTPUTS ->
                ((DslObjectAttribute) other)
                        .getKeys().stream().map(other::getValue).allMatch(this::isProduct);
            case DslAttributeConstants.RESOURCES ->
                kinds.get(DslConstants.RESOURCE_ENTITY)
                        .contains(other.getValue(DslAttributeConstants.RESOURCE_ID)
                                .getAtom()
                                .toString());
            default -> kinds.get(kind).contains(other.getAtom().toString());
        };
    }

    private boolean isProduct(final DslAttributeValue relation) {
        return kinds.get(DslConstants.PRODUCT_ENTITY)
                .contains(relation.getValue(DslAttributeConstants.PRODUCT_ID)
                        .getAtom()
                        .toString());
    }
}
