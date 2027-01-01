/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Separates the parts of a PPR-DSL model from the complete products.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.product.Product;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * A PPR-DSL model describes parts and the complete products that are built from
 * them. Parts have the attribute <code>partialProduct</code>. A product that a
 * part needs is also a part, even if the attribute is missing.
 */
class ProductParts {

    private static final Logger LOGGER = LogManager.getLogger();

    private final Map<String, Product> parts = new LinkedHashMap<>();
    private final Collection<Product> products;

    ProductParts(final AssemblySequence assemblySequence) {
        products = assemblySequence.getProducts().values();
        final List<Product> marked = products.stream()
                .filter(product -> new PprElement(product).isPartial())
                .toList();
        marked.forEach(part -> parts.put(part.getId(), part));
        marked.forEach(this::addNeededParts);
    }

    private void addNeededParts(final Product part) {
        Stream.of(part.getImplementedProducts(), part.getChildren(), part.getRequires())
                .flatMap(List::stream)
                .filter(needed -> parts.putIfAbsent(needed.getId(), needed) == null)
                .forEach(this::addNeededParts);
    }

    void warnAboutMissingAttributes() {
        parts.values().stream()
                .map(PprElement::new)
                .filter(part -> !part.isPartial())
                .forEach(part -> LOGGER.warn(
                        "{} is not marked as a partial product, but another part needs it. It becomes a feature",
                        part.id()));
    }

    Collection<Product> getParts() {
        return parts.values();
    }

    /** Returns the parts that every product has. */
    List<Product> getCommonParts() {
        return getCommonProducts().stream()
                .flatMap(common -> common.getRequires().stream())
                .filter(part -> parts.containsKey(part.getId()))
                .distinct()
                .toList();
    }

    /**
     * Returns the abstract products that describe what all complete products have in
     * common, because all others implement them.
     */
    List<Product> getCommonProducts() {
        final List<Product> complete = products.stream()
                .filter(product -> !parts.containsKey(product.getId()))
                .toList();
        return complete.stream()
                .filter(Product::isAbstract)
                .filter(common -> complete.stream()
                        .filter(product -> !product.isAbstract() || !isImplemented(product, complete))
                        .allMatch(product -> product.equals(common) || isImplementedBy(common, product)))
                .toList();
    }

    private boolean isImplemented(final Product product, final List<Product> others) {
        return others.stream().anyMatch(other -> isImplementedBy(product, other));
    }

    private boolean isImplementedBy(final Product common, final Product product) {
        return product.getImplementedProducts().stream()
                .anyMatch(implemented ->
                        implemented.getId().equals(common.getId()) || isImplementedBy(common, implemented));
    }

    /** Returns the parts that have the given one as a child. */
    List<Product> getParents(final Product child) {
        return parts.values().stream()
                .filter(part -> part.getChildren().stream()
                        .anyMatch(other -> other.getId().equals(child.getId())))
                .toList();
    }
}
