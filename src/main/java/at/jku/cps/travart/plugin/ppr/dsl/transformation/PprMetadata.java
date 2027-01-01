/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Stores a PPR-DSL model in the attributes of a UVL model.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.sqi.ppr.dsl.reader.constants.DslConstants;
import at.sqi.ppr.dsl.serializer.AttributeDslSerializer;
import at.sqi.ppr.dsl.serializer.ConstraintDslSerializer;
import at.sqi.ppr.dsl.serializer.DslSerializerException;
import at.sqi.ppr.dsl.serializer.ProcessDslSerializer;
import at.sqi.ppr.dsl.serializer.ProductDslSerializer;
import at.sqi.ppr.dsl.serializer.ResourceDslSerializer;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.NamedObject;
import at.sqi.ppr.model.constraint.Constraint;
import at.sqi.ppr.model.process.Process;
import at.sqi.ppr.model.product.Product;
import at.sqi.ppr.model.resource.Resource;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Every feature has an attribute with its element as it is written in the
 * PPR-DSL. The root has everything that is not a feature.
 */
class PprMetadata {

    static final String KEY = "pprDsl";

    private final FeatureModel model;

    PprMetadata(final FeatureModel model) {
        this.model = model;
    }

    void write(final AssemblySequence asq) throws NotSupportedVariabilityTypeException {
        try {
            final List<String> others = new ArrayList<>();
            for (final NamedObject attribute : asq.getDefinedAttributes().values()) {
                others.add(new AttributeDslSerializer().serializeAttribute(attribute));
            }
            // Only products can have the same name as another element, so they are the first
            for (final Product product : asq.getProducts().values()) {
                final String text = product.getName() == null
                        ? undefined(DslConstants.PRODUCT_ENTITY, product.getId())
                        : new ProductDslSerializer().serializeProduct(product);
                if (isPart(product.getId(), asq)) {
                    write(product.getId(), text);
                } else {
                    others.add(text);
                }
            }
            for (final Resource resource : asq.getResources().values()) {
                write(
                        resource.getId(),
                        resource.getName() == null
                                ? undefined(DslConstants.RESOURCE_ENTITY, resource.getId())
                                : new ResourceDslSerializer().serializeResource(resource));
            }
            for (final Process process : asq.getProcesses().values()) {
                write(
                        process.getId(),
                        process.getName() == null
                                ? undefined(DslConstants.PROCESS_ENTITY, process.getId())
                                : new ProcessDslSerializer().serializeProcess(process, asq));
            }
            for (final Constraint constraint : asq.getGlobalConstraints()) {
                others.add(new ConstraintDslSerializer().serializeConstraint(constraint));
            }
            writeOthers(others);
        } catch (final DslSerializerException e) {
            throw new NotSupportedVariabilityTypeException(e);
        }
    }

    private boolean isPart(final String product, final AssemblySequence asq) {
        return model.getFeatureMap().containsKey(product)
                && !asq.getResources().containsKey(product)
                && !asq.getProcesses().containsKey(product);
    }

    /** An element that is only used gets no properties, so the way back can see it. */
    private String undefined(final String kind, final String id) {
        return kind + " \"" + id + "\": {}";
    }

    private void write(final String feature, final String text) {
        TraVarTUtils.addAttribute(model.getFeatureMap().get(feature), KEY, escape(text));
    }

    /** One attribute for each text, because not every plugin can read lists and nested attributes. */
    private void writeOthers(final List<String> texts) {
        TraVarTUtils.addAttribute(model.getRootFeature(), KEY, true);
        for (int i = 0; i < texts.size(); i++) {
            TraVarTUtils.addAttribute(model.getRootFeature(), KEY + (i + 1), escape(texts.get(i)));
        }
    }

    /** UVL texts have one line and no single quotes. */
    private String escape(final String text) {
        return text.strip().replaceAll("\n\t*", " ").replace("&", "&amp;").replace("'", "&apos;");
    }

    private String unescape(final String text) {
        return text.replace("&apos;", "'").replace("&amp;", "&");
    }

    /** Returns whether the model was written in the PPR-DSL. */
    boolean exists() {
        return Boolean.TRUE.equals(get(model.getRootFeature()));
    }

    /** Returns the definitions of attributes, the complete products and the constraints. */
    List<String> readOthers() {
        return model.getRootFeature().getAttributes().values().stream()
                .filter(attribute -> attribute.getName().matches(KEY + "\\d{1,9}"))
                .sorted(Comparator.comparing(
                        attribute -> Integer.parseInt(attribute.getName().substring(KEY.length()))))
                .map(attribute -> unescape(attribute.getValue().toString()))
                .toList();
    }

    /** Returns the element of a feature. New features have none. */
    Optional<String> read(final Feature feature) {
        return Optional.ofNullable(get(feature))
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(this::unescape);
    }

    private Object get(final Feature feature) {
        return feature.getAttributes().containsKey(KEY)
                ? feature.getAttributes().get(KEY).getValue()
                : null;
    }
}
