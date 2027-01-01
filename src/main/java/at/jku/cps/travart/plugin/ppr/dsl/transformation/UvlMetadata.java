/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Stores a UVL model in the attributes of a PPR-DSL model.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.core.helpers.UVLTexts;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.product.Product;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Every product has an attribute with its feature as it is written in UVL, and
 * one with its group. The product of the root has no group, but all constraints.
 */
class UvlMetadata {

    static final String FEATURE = "uvlFeature";
    static final String GROUP = "uvlGroup";
    static final String CONSTRAINTS = "uvlConstraints";

    /** Texts of the PPR-DSL have only one line. */
    private static final String LINE = "\n";

    private final AssemblySequence asq;
    private final ElementAttributes attributes;

    UvlMetadata(final AssemblySequence asq) {
        this.asq = asq;
        attributes = new ElementAttributes(asq);
    }

    void write(final FeatureModel model) {
        final Feature root = model.getRootFeature();
        write(
                root.getFeatureName(),
                CONSTRAINTS,
                model.getConstraints().stream().map(UVLTexts::writeConstraint).collect(Collectors.joining(LINE)),
                "The constraints of the UVL model");
        writeFeature(root);
    }

    private void writeFeature(final Feature feature) {
        write(feature.getFeatureName(), FEATURE, UVLTexts.writeFeature(feature), "The feature in the UVL model");
        final List<Group> groups = feature.getChildren();
        for (int i = 0; i < groups.size(); i++) {
            final Group group = groups.get(i);
            final String type = group.GROUPTYPE == Group.GroupType.GROUP_CARDINALITY
                    ? "[" + group.getCardinality().lower + ".." + group.getCardinality().upper + "]"
                    : group.GROUPTYPE.name().toLowerCase();
            int position = 1;
            for (final Feature child : group.getFeatures()) {
                write(
                        child.getFeatureName(),
                        GROUP,
                        i + 1 + "." + position++ + " " + type + " " + feature.getFeatureName(),
                        "The group in the UVL model: its number, the position of the feature, its type and the feature above it");
                writeFeature(child);
            }
        }
    }

    private void write(final String product, final String name, final String text, final String description) {
        attributes.setText(asq.getProducts().get(product), name, escape(text), description, "");
    }

    /** Texts of the PPR-DSL have no double quotes. */
    private String escape(final String text) {
        return text.replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("\r", "")
                .replace(LINE, "&#10;");
    }

    private String unescape(final String text) {
        return text.replace("&#10;", LINE).replace("&quot;", "\"").replace("&amp;", "&");
    }

    /** Returns the product of the root. There is none if the model was written in the PPR-DSL. */
    Optional<Product> findRoot() {
        return asq.getProducts().values().stream()
                .filter(product ->
                        readFeature(product).isPresent() && readGroup(product).isEmpty())
                .findFirst();
    }

    /** New products have no feature. */
    Optional<String> readFeature(final Product product) {
        return read(product, FEATURE);
    }

    Optional<UvlGroup> readGroup(final Product product) {
        return read(product, GROUP).map(UvlGroup::new);
    }

    List<String> readConstraints(final Product root) {
        return read(root, CONSTRAINTS).stream().flatMap(String::lines).toList();
    }

    private Optional<String> read(final Product product, final String name) {
        final PprElement element = new PprElement(product);
        return element.hasAttribute(name)
                ? Optional.of(unescape(element.attributeValue(name).toString())).filter(text -> !text.isEmpty())
                : Optional.empty();
    }
}
