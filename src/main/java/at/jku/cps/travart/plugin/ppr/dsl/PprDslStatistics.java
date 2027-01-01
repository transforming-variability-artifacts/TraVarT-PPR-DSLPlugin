/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Counts the elements of a PPR-DSL model.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl;

import at.jku.cps.travart.core.common.IStatistics;
import at.jku.cps.travart.plugin.ppr.dsl.transformation.PprElement;
import at.sqi.ppr.model.AssemblySequence;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.apache.logging.log4j.Logger;

/** Counts the elements and the constraints of a PPR-DSL model. */
public class PprDslStatistics implements IStatistics<AssemblySequence> {

    /** Counts the products, processes and resources. */
    @Override
    public int getVariabilityElementsCount(final AssemblySequence model) {
        return model.getProducts().size()
                + model.getProcesses().size()
                + model.getResources().size();
    }

    /** Counts the constraints of the model, and what each element requires and excludes. */
    @Override
    public int getConstraintsCount(final AssemblySequence model) {
        return model.getGlobalConstraints().size()
                + Stream.of(productsOf(model), processesOf(model), resourcesOf(model))
                        .flatMap(List::stream)
                        .mapToInt(element ->
                                element.required().size() + element.excluded().size())
                        .sum();
    }

    @Override
    public void logModelStatistics(final Logger logger, final AssemblySequence model) {
        final List<PprElement> products = productsOf(model);
        logger.info("#Products: {}", products.size());
        logger.info("#Complete Products: {}", count(products, product -> !product.isPartial()));
        logger.info("#Partial Products: {}", count(products, PprElement::isPartial));
        logElements(logger, "Products", products);
        logger.info("#Processes: {}", model.getProcesses().size());
        logElements(logger, "Processes", processesOf(model));
        logger.info("#Resources: {}", model.getResources().size());
        logElements(logger, "Resources", resourcesOf(model));
        logger.info("#Global Constraints: {}", model.getGlobalConstraints().size());
        logger.info("#Constraints: {}", getConstraintsCount(model));
    }

    private void logElements(final Logger logger, final String kind, final List<PprElement> elements) {
        logger.info("#Abstract {}: {}", kind, count(elements, PprElement::isAbstract));
        logger.info(
                "#Implementing {}: {}",
                kind,
                count(elements, element -> !element.implemented().isEmpty()));
        logger.info(
                "#{} that require others: {}",
                kind,
                count(elements, element -> !element.required().isEmpty()));
        logger.info(
                "#{} that exclude others: {}",
                kind,
                count(elements, element -> !element.excluded().isEmpty()));
    }

    private long count(final List<PprElement> elements, final Predicate<PprElement> condition) {
        return elements.stream().filter(condition).count();
    }

    private List<PprElement> productsOf(final AssemblySequence model) {
        return model.getProducts().values().stream().map(PprElement::new).toList();
    }

    private List<PprElement> processesOf(final AssemblySequence model) {
        return model.getProcesses().values().stream().map(PprElement::new).toList();
    }

    private List<PprElement> resourcesOf(final AssemblySequence model) {
        return model.getResources().values().stream().map(PprElement::new).toList();
    }
}
