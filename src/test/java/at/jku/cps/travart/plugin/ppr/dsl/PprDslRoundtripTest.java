/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Tests the round trip from PPR-DSL to UVL and back.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.plugin.ppr.dsl.io.PprDslFormat;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.product.Product;
import de.vill.main.UVLModelFactory;
import de.vill.model.FeatureModel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The rules are described in the section Metadata of docs/PprDslToUVL.md. */
class PprDslRoundtripTest {

    private static final int LIMIT = 10_000;
    private static final Path FOLDER = Path.of("src/test/resources");

    private static final String CAR = """
			Attribute "partialProduct": { description: "A part", defaultValue: "false", type: "String" }
			Attribute "deltaFile": { description: "File", defaultValue: "", type: "String" }
			Attribute "cost": { description: "Euro", defaultValue: 1.0, type: "Number", unit: "EUR", entityType: "Product" }
			Product "Engine": { name: "Kevin's engine & more", isAbstract: true, partialProduct: "true" }
			Product "Gas": { name: "Gas", partialProduct: "true", implements: [ "Engine" ], cost: 20.0 }
			Product "Electric": { name: "Electric", partialProduct: "true", implements: [ "Engine" ], excludes: [ "Gas" ] }
			Product "Radio": { name: "Radio", partialProduct: "true", requires: [ "Electric" ], deltaFile: "radio.delta" }
			Product "Car": { name: "Car", isAbstract: true, requires: [ "Engine" ] }
			Product "GasCar": { name: "GasCar", implements: [ "Car" ], requires: [ "Gas" ] }
			Resource "Robot": { name: "Robot" }
			Resource "Press": { name: "Press" }
			Process "MountGas": { name: "MountGas", inputs: [ { productId: "Gas", minCost: 2.0 } ], outputs: [ { "O1": { productId: "GasCar", costWeight: 1.0 } } ], resources: [ { resourceId: "Robot", minCost: 1.0, maxCost: 3.0 } ] }
			Process "Paint": { name: "Paint", inputs: [ { productId: "GasCar", comesFrom: "O1" } ], requires: [ "MountGas" ] }
			Constraint "NoRadio": { definition: "Gas, Radio -> Gas implies not Radio", message: "No power" }
			""";

    private final PPRDSLIPluginImpl plugin = new PPRDSLIPluginImpl();

    private AssemblySequence read(String text) throws Exception {
        return plugin.getDeserializer().deserialize(text, PprDslFormat.DSL_FORMAT);
    }

    private String toUvl(String pprDsl) throws Exception {
        return plugin.getTransformer()
                .transform(read(pprDsl), "factory.dsl", STRATEGY.ROUNDTRIP, false)
                .toString()
                .replace(" ".repeat(8), "\t");
    }

    /** Also writes and reads the result, like TraVarT does it. */
    private AssemblySequence toPprDsl(String uvl) throws Exception {
        return read(plugin.getSerializer()
                .serialize(plugin.getTransformer()
                        .transform(new UVLModelFactory().parse(uvl), "Factory", STRATEGY.ROUNDTRIP, false)));
    }

    /** Every element is one entry, because only the order of the elements can change. */
    private Set<String> describe(AssemblySequence model) throws Exception {
        return new TreeSet<>(
                Arrays.asList(plugin.getSerializer().serialize(model).split("\n(?=[A-Z])")).stream()
                        .map(String::strip)
                        .toList());
    }

    /** Checks that the text exists, so that a test does not work with the unchanged model. */
    private String replace(String text, String old, String replacement) {
        assertTrue(text.contains(old), old + " is missing in " + text);
        return text.replace(old, replacement);
    }

    private String addConstraint(String uvl, String constraint) {
        return replace(uvl, "constraints\n", "constraints\n\t" + constraint + "\n");
    }

    /** The changed UVL model and the result have the same configurations. */
    private AssemblySequence assertSameConfigurations(String uvl) throws Exception {
        AssemblySequence result = toPprDsl(uvl);
        FeatureModel changed = new UVLModelFactory().parse(uvl);
        FeatureModel again = plugin.getTransformer().transform(result, "factory.dsl");
        Set<String> features = new TreeSet<>(changed.getFeatureMap().keySet());
        // The transformation always adds them
        features.removeAll(Set.of("product", "process", "resource"));
        Set<Set<String>> expected = new UvlConfigurations(changed).of(features, LIMIT);
        features.retainAll(again.getFeatureMap().keySet());
        assertEquals(expected, new UvlConfigurations(again).of(features, LIMIT));
        return result;
    }

    private List<String> ids(List<Product> products) {
        return products.stream().map(Product::getId).toList();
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
    void unchangedModelComesBack(String name) throws Exception {
        String text = Files.readString(FOLDER.resolve(name + ".dsl"));
        assertEquals(describe(read(text)), describe(toPprDsl(toUvl(text))));
    }

    @Test
    void everyPropertyComesBack() throws Exception {
        assertEquals(describe(read(CAR)), describe(toPprDsl(toUvl(CAR))));
    }

    @Test
    void elementThatIsOnlyUsedComesBack() throws Exception {
        String text = CAR + "Product \"Box\": { name: \"Box\", partialProduct: \"true\", requires: [ \"Unknown\" ] }\n";
        AssemblySequence result = plugin.getTransformer()
                .transform(new UVLModelFactory().parse(toUvl(text)), "Factory", STRATEGY.ROUNDTRIP, false);
        assertEquals(null, result.getProducts().get("Unknown").getName());
        assertEquals(List.of("Unknown"), ids(result.getProducts().get("Box").getRequires()));
    }

    @Test
    void contradictoryElementsStayInTheModel() throws Exception {
        String text =
                CAR + "Process \"Never\": { name: \"Never\", requires: [ \"Paint\" ], excludes: [ \"Paint\" ] }\n";
        assertTrue(plugin.getTransformer()
                .transform(read(text), "Factory")
                .getFeatureMap()
                .containsKey("Never"));
        assertEquals(describe(read(text)), describe(toPprDsl(toUvl(text))));
    }

    @Test
    void onlyRoundtripUsesMetadata() throws Exception {
        assertFalse(plugin.getTransformer()
                .transform(read(CAR), "Factory")
                .toString()
                .contains("pprDsl"));
        AssemblySequence oneWay = plugin.getTransformer().transform(new UVLModelFactory().parse(toUvl(CAR)), "Factory");
        assertFalse(oneWay.getDefinedAttributes().containsKey("pprDsl"));
        assertFalse(oneWay.getProducts().containsKey("GasCar"));
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = ';',
            value = {
                "Paint & Press",
                "Radio => Press",
                "Paint => !Press",
                "Press | Radio",
                "MountGas <=> Paint",
                "!Electric",
                "Robot => Press",
                "Gas"
            })
    void newConstraintIsAdded(String constraint) throws Exception {
        assertSameConfigurations(addConstraint(toUvl(CAR), constraint));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Electric => !(Gas)",
                "Radio => Electric",
                "MountGas => Gas",
                "MountGas => Robot",
                "Paint => MountGas",
                "Gas => !(Radio)"
            })
    void deletedConstraintIsRemoved(String constraint) throws Exception {
        assertSameConfigurations(replace(toUvl(CAR), "\t" + constraint + "\n", ""));
    }

    @Test
    void deletedConstraintRemovesTheInput() throws Exception {
        AssemblySequence result = toPprDsl(replace(toUvl(CAR), "\tMountGas => Gas\n", ""));
        assertTrue(result.getInputRelationsOfProcess(result.getProcesses().get("MountGas"))
                .isEmpty());
        assertEquals(
                1,
                result.getResourceRelationsOfProcess(result.getProcesses().get("MountGas"))
                        .size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"alternative", "mandatory", "optional", "[0..1]", "[2..2]"})
    void changedGroupIsTransferred(String type) throws Exception {
        assertSameConfigurations(toUvl(CAR).replaceFirst("\\bor\\n", type + "\n"));
    }

    @Test
    void partThatIsNotMandatoryAnyMoreIsNotRequired() throws Exception {
        // Below product. The group below the root stays mandatory
        String uvl = toUvl(CAR);
        int start = uvl.indexOf("mandatory", uvl.indexOf("product {"));
        AssemblySequence result = assertSameConfigurations(
                uvl.substring(0, start) + uvl.substring(start).replaceFirst("mandatory", "optional"));
        assertTrue(result.getProducts().get("Car").getRequires().isEmpty());
    }

    @Test
    void newFeatureGetsTheKindAboveIt() throws Exception {
        String uvl = toUvl(CAR);
        for (String kind : List.of("product", "resource", "process")) {
            int start = uvl.indexOf("\n", uvl.indexOf(kind + " {")) + 1;
            String indentation = uvl.substring(
                    start, uvl.indexOf(uvl.substring(start).strip().substring(0, 5), start));
            uvl = uvl.substring(0, start) + indentation + "optional\n" + indentation + "\tNew_" + kind + "\n"
                    + uvl.substring(start);
        }
        AssemblySequence result = assertSameConfigurations(uvl);
        assertTrue(result.getProducts().containsKey("New_product"));
        assertTrue(result.getResources().containsKey("New_resource"));
        assertTrue(result.getProcesses().containsKey("New_process"));
        assertEquals(List.of("Engine"), ids(result.getProducts().get("Car").getRequires()));
    }

    @Test
    void renamedFeatureKeepsItsProperties() throws Exception {
        String text = replace(CAR, "Product \"Radio\"", "Product \"Radio1\"")
                .replace("Radio -> Gas implies not Radio", "Radio1 -> Gas implies not Radio1");
        AssemblySequence result = assertSameConfigurations(toUvl(text)
                .replaceAll("(\\s)Radio1( \\{| =>|\\))", "$1Radio2$2")
                .replace("!(Radio1)", "!(Radio2)"));
        assertEquals("Radio", result.getProducts().get("Radio2").getName());
        assertEquals(
                "radio.delta",
                result.getProducts()
                        .get("Radio2")
                        .getAttributes()
                        .get("deltaFile")
                        .getValueObject());
        assertFalse(result.getProducts().containsKey("Radio1"));
    }

    @Test
    void changedAttributesAreTransferred() throws Exception {
        AssemblySequence result = toPprDsl(replace(
                replace(toUvl(CAR), "deltaFile 'radio.delta'", "cost 5"),
                "Electric {",
                "Electric {deltaFile 'e.delta', colour 'red', "));
        Product radio = result.getProducts().get("Radio");
        assertEquals("", radio.getAttributes().get("deltaFile").getValueObject());
        assertEquals(5.0, radio.getAttributes().get("cost").getValueObject());
        Product electric = result.getProducts().get("Electric");
        assertEquals("e.delta", electric.getAttributes().get("deltaFile").getValueObject());
        assertEquals("red", electric.getAttributes().get("colour").getValueObject());
    }

    @Test
    void abstractFeatureCanBeChanged() throws Exception {
        String uvl = toUvl(CAR).replaceFirst("(Engine \\{.*), abstract true\\}", "$1}");
        assertFalse(assertSameConfigurations(uvl).getProducts().get("Engine").isAbstract());
    }

    @Test
    void nameOfACompleteProductCannotBeUsed() throws Exception {
        String uvl = toUvl(CAR).replaceFirst("(?m)^(\\t*)Radio \\{", "$1GasCar\n$1Radio {");
        assertThrows(NotSupportedVariabilityTypeException.class, () -> toPprDsl(uvl));
    }

    @Test
    void unreadableMetadataIsReported() throws Exception {
        String uvl = replace(toUvl(CAR), "Resource \"Press\": {", "Resource \"Press\" {");
        assertThrows(NotSupportedVariabilityTypeException.class, () -> toPprDsl(uvl));
    }
}
