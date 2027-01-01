/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.plugin.ppr.dsl.transformation.PprElement;
import at.jku.cps.travart.plugin.ppr.dsl.transformation.PprModelTransformerImpl;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.NamedObject;
import at.sqi.ppr.model.process.Process;
import at.sqi.ppr.model.product.Product;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Writes models, reads them again and compares everything. */
class PprDslSerializerTest {

    private static final Path FOLDER = Path.of("src/test/resources");

    @TempDir
    private Path folder;

    private AssemblySequence writeAndRead(AssemblySequence model) throws Exception {
        Path file = folder.resolve("model.dsl");
        new PprDslSerializer().serializeToFile(model, file);
        return new PprDslDeserializer().deserializeFromFile(file);
    }

    /** Describes all properties of a model as text. */
    private Map<String, Object> describe(AssemblySequence model) {
        Map<String, Object> facts = new TreeMap<>();
        model.getDefinedAttributes()
                .values()
                .forEach(attribute -> facts.put(
                        "Attribute " + attribute.getName(),
                        attribute.getDescription() + ", " + attribute.getType() + ", " + attribute.getUnit() + ", "
                                + attribute.getEntityType() + ", " + attribute.getDefaultValueObject()));
        model.getProducts()
                .values()
                .forEach(product -> facts.put(
                        "Product " + product.getId(),
                        List.of(
                                String.valueOf(product.getName()),
                                describe(new PprElement(product)),
                                names(product.getChildren(), Product::getId))));
        model.getResources()
                .values()
                .forEach(resource -> facts.put(
                        "Resource " + resource.getId(),
                        List.of(String.valueOf(resource.getName()), describe(new PprElement(resource)))));
        model.getProcesses()
                .values()
                .forEach(process -> facts.put(
                        "Process " + process.getId(),
                        List.of(
                                String.valueOf(process.getName()),
                                describe(new PprElement(process)),
                                relations(model, process))));
        model.getGlobalConstraints()
                .forEach(constraint -> facts.put(
                        "Constraint " + constraint.getId(),
                        constraint.getDefinition() + ", " + constraint.getMessage()));
        return facts;
    }

    private String describe(PprElement element) {
        Map<String, Object> attributes = new TreeMap<>();
        for (NamedObject attribute : element.attributes().values()) {
            attributes.put(attribute.getName(), String.valueOf(attribute.getValueObject()));
        }
        return element.isAbstract() + ", " + attributes + ", " + element.implemented() + ", " + element.required()
                + ", " + element.excluded();
    }

    private List<String> relations(AssemblySequence model, Process process) {
        return List.of(
                names(
                        model.getInputRelationsOfProcess(process),
                        input -> input.getProduct().getId() + " " + input.getMinCost() + " " + input.getMaxCost()),
                names(
                        model.getOutputProductProcessRelationOfProcess(process),
                        output -> output.getId() + " " + output.getProduct().getId() + " " + output.getWeight()),
                names(
                        model.getResourceRelationsOfProcess(process),
                        resource -> resource.getResource().getId() + " " + resource.getMinCost() + " "
                                + resource.getMaxCost()));
    }

    private <T> String names(Collection<T> elements, Function<T, String> toName) {
        return elements.stream().map(toName).toList().toString();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "car",
                "cpps-var-case-studies/chesspiece",
                "cpps-var-case-studies/rockerswitch",
                "cpps-var-case-studies/shiftfork",
                "cpps-var-case-studies/truck",
                "cpps-var-case-studies/waterfilter",
                "cpps-var-case-studies/waterfilter_without_components"
            })
    void writtenModelIsTheSame(String name) throws Exception {
        Path file = FOLDER.resolve(name + ".dsl");
        AssemblySequence written = writeAndRead(new PprDslDeserializer().deserializeFromFile(file));
        AssemblySequence model = new PprDslDeserializer().deserializeFromFile(file);
        assertEquals(describe(model), describe(written));
        PprModelTransformerImpl transformer = new PprModelTransformerImpl();
        assertEquals(
                transformer.transform(model, "Factory").getFeatureMap().keySet(),
                transformer.transform(written, "Factory").getFeatureMap().keySet());
    }

    @Test
    void implementedElementIsWrittenFirst() throws Exception {
        Product engine = new Product("Engine", "Engine");
        Product gas = new Product("Gas", "Gas");
        gas.getImplementedProducts().add(engine);
        AssemblySequence model = new AssemblySequence();
        model.getProducts().put("Gas", gas);
        model.getProducts().put("Engine", engine);
        assertEquals(
                List.of("Engine", "Gas"),
                List.copyOf(writeAndRead(model).getProducts().keySet()));
    }

    @Test
    void textThatCannotBeWrittenIsReported() {
        AssemblySequence model = new AssemblySequence();
        model.getProducts().put("A", new Product("A", "The \"best\" one"));
        assertThrows(NotSupportedVariabilityTypeException.class, () -> new PprDslSerializer().serialize(model));
    }
}
