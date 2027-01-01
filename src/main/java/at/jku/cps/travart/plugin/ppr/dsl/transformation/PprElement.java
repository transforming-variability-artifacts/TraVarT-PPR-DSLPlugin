/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * A product, process or resource of a PPR-DSL model.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.sqi.ppr.model.NamedObject;
import at.sqi.ppr.model.process.Process;
import at.sqi.ppr.model.product.Product;
import at.sqi.ppr.model.resource.Resource;
import java.util.List;
import java.util.Map;

/**
 * The common view on products, processes and resources. The PPR-DSL library has
 * no common type for them, although they have the same properties.
 *
 * @param id          the unique name
 * @param isAbstract  whether it only describes what its implementations have in
 *                    common
 * @param attributes  the attributes by their names
 * @param implemented the names of the elements that it implements
 * @param required    the names of the elements that it requires
 * @param excluded    the names of the elements that it excludes
 */
public record PprElement(
        String id,
        boolean isAbstract,
        Map<String, NamedObject> attributes,
        List<String> implemented,
        List<String> required,
        List<String> excluded) {

    /** Creates the common view on a product. */
    public PprElement(final Product product) {
        this(
                product.getId(),
                product.isAbstract(),
                product.getAttributes(),
                product.getImplementedProducts().stream().map(Product::getId).toList(),
                product.getRequires().stream().map(Product::getId).toList(),
                product.getExcludes().stream().map(Product::getId).toList());
    }

    /** Creates the common view on a process. */
    public PprElement(final Process process) {
        this(
                process.getId(),
                process.isAbstract(),
                process.getAttributes(),
                process.getImplementedProcesses().stream().map(Process::getId).toList(),
                process.getRequires().stream().map(Process::getId).toList(),
                process.getExcludes().stream().map(Process::getId).toList());
    }

    /** Creates the common view on a resource. */
    public PprElement(final Resource resource) {
        this(
                resource.getId(),
                resource.isAbstract(),
                resource.getAttributes(),
                resource.getImplementedResources().stream().map(Resource::getId).toList(),
                resource.getRequires().stream().map(Resource::getId).toList(),
                resource.getExcludes().stream().map(Resource::getId).toList());
    }

    /** Returns whether it is a part of a product, and not a complete product. */
    public boolean isPartial() {
        return hasAttribute(DefaultPprDslTransformationProperties.PARTIAL_PRODUCT_ATTRIBUTE)
                && Boolean.parseBoolean(attributeValue(DefaultPprDslTransformationProperties.PARTIAL_PRODUCT_ATTRIBUTE)
                        .toString());
    }

    /** Returns whether this element has a value for an attribute. */
    public boolean hasAttribute(final String name) {
        return attributes.containsKey(name) && attributes.get(name).getValueObject() != null;
    }

    /** Returns the value of an attribute that this element has. */
    public Object attributeValue(final String name) {
        return attributes.get(name).getValueObject();
    }
}
