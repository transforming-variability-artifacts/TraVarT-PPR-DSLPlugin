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
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.product.Product;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Reading PPR-DSL files with the PPR-DSL library. */
class PprDslDeserializerTest {

    private static final Path CASE_STUDIES = Path.of("src/test/resources/cpps-var-case-studies");

    private final PprDslDeserializer deserializer = new PprDslDeserializer();

    private AssemblySequence read(String text) throws NotSupportedVariabilityTypeException {
        return deserializer.deserialize(text, PprDslFormat.DSL_FORMAT);
    }

    /** Finds the names in the text, without the library. */
    private static Set<String> namesIn(Path file, String kind) throws IOException {
        return Pattern.compile("^\\s*" + kind + "\\s+\"([^\"]+)\"", Pattern.MULTILINE)
                .matcher(Files.readString(file))
                .results()
                .map((MatchResult r) -> r.group(1))
                .collect(Collectors.toSet());
    }

    @ParameterizedTest
    @CsvSource({
        "chesspiece, 26, 19, 5, 4, 6",
        "rockerswitch, 46, 59, 13, 4, 1",
        "shiftfork, 24, 36, 16, 8, 2",
        "truck, 12, 13, 3, 3, 2",
        "waterfilter, 54, 28, 13, 0, 1",
        "waterfilter_without_components, 48, 36, 13, 14, 2"
    })
    void caseStudiesAreComplete(
            String name, int products, int processes, int resources, int constraints, int attributes) throws Exception {
        Path file = CASE_STUDIES.resolve(name + ".dsl");
        AssemblySequence model = deserializer.deserializeFromFile(file);
        assertEquals(products, model.getProducts().size());
        assertEquals(processes, model.getProcesses().size());
        assertEquals(resources, model.getResources().size());
        assertEquals(constraints, model.getGlobalConstraints().size());
        assertEquals(attributes, model.getDefinedAttributes().size());
        assertTrue(model.getProducts().keySet().containsAll(namesIn(file, "Product")));
        assertEquals(namesIn(file, "Process"), model.getProcesses().keySet());
        assertEquals(namesIn(file, "Resource"), model.getResources().keySet());
    }

    @Test
    void unknownProductIsAdded() throws Exception {
        // Two products of waterfilter_without_components are only used, but not defined
        Set<String> products = deserializer
                .deserializeFromFile(CASE_STUDIES.resolve("waterfilter_without_components.dsl"))
                .getProducts()
                .keySet();
        assertTrue(products.containsAll(Set.of("Freshwatertank", "FreshwatertankXL")));
    }

    @Test
    void textIsRead() throws Exception {
        AssemblySequence model = read("""
				Product "Engine": { name: "Engine", isAbstract: true }
				Product "Gas": { name: "Gas", implements: [ "Engine" ] }
				Product "Electric": { name: "Electric", implements: [ "Engine" ], excludes: [ "Gas" ] }
				""");
        Product engine = model.getProducts().get("Engine");
        Product gas = model.getProducts().get("Gas");
        Product electric = model.getProducts().get("Electric");
        assertEquals(3, model.getProducts().size());
        assertTrue(engine.isAbstract());
        assertEquals(engine, gas.getImplementedProducts().get(0));
        assertEquals(gas, electric.getExcludes().get(0));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                // Not a known element
                "Feature \"A\": { name: \"A\" }",
                // The library throws a ClassCastException
                "Product \"A\": { name: \"A\", isAbstract: 5 }",
                // The library only logs it
                "Product \"A\": { name: \"A\", children: [ \"A\" ] }"
            })
    void invalidModelIsReported(String text) {
        assertThrows(NotSupportedVariabilityTypeException.class, () -> read(text));
    }

    @Test
    void missingFileIsReported() {
        assertThrows(IOException.class, () -> deserializer.deserializeFromFile(Path.of("missing.dsl")));
    }
}
