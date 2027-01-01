/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * The products, processes and resources of a PPR-DSL model.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.plugin.ppr.dsl.transformation.PprKind.Relations;
import at.sqi.ppr.dsl.reader.constants.DslConstants;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.process.Process;
import at.sqi.ppr.model.product.Product;
import at.sqi.ppr.model.resource.Resource;
import java.util.List;
import java.util.Optional;

class PprKinds {

    private final PprKind<Product> products;
    private final PprKind<Process> processes;
    private final PprKind<Resource> resources;

    PprKinds(final AssemblySequence asq) {
        products = new PprKind<>(
                DslConstants.PRODUCT_ENTITY,
                asq.getProducts(),
                asq.getProductAttributes(),
                Product::new,
                PprElement::new,
                new Relations<>(
                        Product::getImplementedProducts,
                        Product::getRequires,
                        Product::getExcludes,
                        Product::getChildren),
                Product::setAbstract);
        processes = new PprKind<>(
                DslConstants.PROCESS_ENTITY,
                asq.getProcesses(),
                asq.getProcessAttributes(),
                Process::new,
                PprElement::new,
                new Relations<>(
                        Process::getImplementedProcesses,
                        Process::getRequires,
                        Process::getExcludes,
                        Process::getChildren),
                Process::setAbstract);
        resources = new PprKind<>(
                DslConstants.RESOURCE_ENTITY,
                asq.getResources(),
                asq.getResourceAttributes(),
                Resource::new,
                PprElement::new,
                new Relations<>(
                        Resource::getImplementedResources,
                        Resource::getRequires,
                        Resource::getExcludes,
                        Resource::getChildren),
                Resource::setAbstract);
    }

    /** Only complete products can have the same name as a feature, so the products are the last. */
    List<PprKind<?>> getAll() {
        return List.of(resources, processes, products);
    }

    /** Returns the kind that contains the element of a feature. */
    Optional<PprKind<?>> findKind(final String feature) {
        return getAll().stream().filter(kind -> kind.contains(feature)).findFirst();
    }

    PprKind<Product> getProducts() {
        return products;
    }

    PprKind<Process> getProcesses() {
        return processes;
    }

    PprKind<Resource> getResources() {
        return resources;
    }
}
