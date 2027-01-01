/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Tests the transformation from UVL to PPR-DSL.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.jku.cps.travart.plugin.ppr.dsl.io.PprDslFormat;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.product.Product;
import de.vill.main.UVLModelFactory;
import de.vill.model.FeatureModel;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The rules are described in docs/UVLToPprDsl.md. */
class FeatureModelToPprDslTransformerTest {

    private static final int LIMIT = 10_000;

    private final PPRDSLIPluginImpl plugin = new PPRDSLIPluginImpl();

    private FeatureModel read(String... lines) {
        return new UVLModelFactory().parse(String.join("\n", lines) + "\n");
    }

    /** Writes the model to a file and reads it again, like TraVarT does it. */
    private AssemblySequence transform(String... lines) throws Exception {
        AssemblySequence asq = plugin.getTransformer().transform(read(lines), "Model");
        return plugin.getDeserializer().deserialize(plugin.getSerializer().serialize(asq), PprDslFormat.DSL_FORMAT);
    }

    private String[] group(String type, String constraint) {
        String features = """
				features
				    Car
				        optional
				            Body {abstract true}
				                %s
				                    A
				                    "B new"
				                    "C (old)"
				                    D
				            E
				                optional
				                    F
				""".formatted(type);
        return new String[] {constraint.isEmpty() ? features : features + "constraints\n    " + constraint};
    }

    private void assertSameConfigurations(String... lines) throws Exception {
        FeatureModel model = read(lines);
        Set<String> features = new TreeSet<>(model.getFeatureMap().keySet());
        FeatureModel back = plugin.getTransformer().transform(transform(lines), "Model");
        Set<Set<String>> expected = new UvlConfigurations(model).of(features, LIMIT);
        // Features that can never be selected are not part of the result
        features.retainAll(back.getFeatureMap().keySet());
        assertEquals(expected, new UvlConfigurations(back).of(features, LIMIT));
    }

    private List<String> ids(List<Product> products) {
        return products.stream().map(Product::getId).toList();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "mandatory",
                "optional",
                "or",
                "alternative",
                "[0..1]",
                "[1..1]",
                "[1..3]",
                "[1..4]",
                "[2..3]",
                "[2..4]",
                "[0..2]",
                "[3..3]",
                "[4..4]",
                "[5..6]"
            })
    void groupHasTheSameConfigurations(String type) throws Exception {
        assertSameConfigurations(group(type, ""));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "A => F",
                "A => !F",
                "!A => F",
                "(A) => (!(F))",
                "A & F",
                "A | F",
                "!(A & F)",
                "A <=> F",
                "!(A <=> F)",
                "A => (D => F)",
                "(A => D) => F",
                "A => D & F",
                "A & (D | F) => E",
                "!A | !(D | F & A)",
                "\"B new\" | F",
                "\"C (old)\" => \"B new\" & F",
                "!\"C (old)\" | \"B new\"",
                "!E",
                "E"
            })
    void constraintHasTheSameConfigurations(String constraint) throws Exception {
        assertSameConfigurations(group("optional", constraint));
    }

    @Test
    void featuresBecomeParts() throws Exception {
        AssemblySequence asq = transform(
                "features",
                "    Car",
                "        mandatory",
                "            Body",
                "        optional",
                "            Radio");
        Product radio = asq.getProducts().get("Radio");
        assertEquals("true", radio.getAttributes().get("partialProduct").getValueObject());
        assertEquals(List.of("Car"), ids(radio.getImplementedProducts()));
        assertEquals(List.of("Body"), ids(asq.getProducts().get("Car").getRequires()));
        assertTrue(asq.getProcesses().isEmpty());
        assertTrue(asq.getResources().isEmpty());
    }

    @Test
    void oneCompleteProductRequiresWhatIsAlwaysNeeded() throws Exception {
        AssemblySequence asq = transform(
                "features",
                "    Car",
                "        mandatory",
                "            Body",
                "                mandatory",
                "                    Door",
                "        optional",
                "            Radio",
                "                mandatory",
                "                    Antenna");
        Product complete = asq.getProducts().get("Car_product");
        assertTrue(complete.isAbstract());
        assertEquals("false", complete.getAttributes().get("partialProduct").getValueObject());
        assertEquals(List.of("Car", "Body", "Door"), ids(complete.getRequires()));
    }

    @Test
    void completeProductGetsAnUnusedName() throws Exception {
        AssemblySequence asq = transform("features", "    Car", "        optional", "            Car_product");
        assertEquals(
                Set.of("Car", "Car_product", "Car_product_product"),
                asq.getProducts().keySet());
    }

    @Test
    void alternativesExcludeEachOther() throws Exception {
        AssemblySequence asq = transform(group("alternative", ""));
        assertEquals(
                List.of("B new", "C (old)", "D"), ids(asq.getProducts().get("A").getExcludes()));
        assertEquals(
                List.of("A", "B new", "C (old)"), ids(asq.getProducts().get("D").getExcludes()));
        // Body is abstract and needs one of them already
        assertTrue(asq.getGlobalConstraints().isEmpty());
    }

    @Test
    void abstractNeedsAnImplementation() throws Exception {
        assertTrue(transform(group("or", "")).getProducts().get("Body").isAbstract());
        // Body can be selected alone
        assertFalse(transform(group("optional", "")).getProducts().get("Body").isAbstract());
        assertTrue(transform("features", "    Car", "        optional", "            Body {abstract true}")
                .getProducts()
                .get("Body")
                .isAbstract());
    }

    @ParameterizedTest
    @CsvSource({"A => F, 'F', ''", "A => !F, '', 'F'", "(A) => (F), 'F', ''"})
    void simpleConstraintsAreAttributes(String constraint, String requires, String excludes) throws Exception {
        AssemblySequence asq = transform(group("optional", constraint));
        assertEquals(requires, String.join(",", ids(asq.getProducts().get("A").getRequires())));
        assertEquals(excludes, String.join(",", ids(asq.getProducts().get("A").getExcludes())));
        assertTrue(asq.getGlobalConstraints().isEmpty());
    }

    @Test
    void otherConstraintsAreDefinitions() throws Exception {
        AssemblySequence asq = transform(group("optional", "(A | !D) & E => F"));
        assertEquals(
                "A, D, E, F -> (A or not D) and E implies F",
                asq.getGlobalConstraints().get(0).getDefinition());
    }

    @Test
    void constraintWithNumbersIsLeftOut() throws Exception {
        AssemblySequence asq = transform(
                "features",
                "    Car {cost 1}",
                "        optional",
                "            A {cost 2}",
                "            and",
                "constraints",
                "    A.cost > 1",
                "    A | and");
        assertTrue(asq.getGlobalConstraints().isEmpty());
    }

    @Test
    void attributesAreKept() throws Exception {
        AssemblySequence asq = transform(
                "features",
                "    Car {cost 2, 'free text' 1}".replace("'", "\""),
                "        optional",
                "            A {cost 3.5, electric true, colour 'dark red', name 'x', sizes [1, 2]}",
                "            B {colour 7}");
        Product a = asq.getProducts().get("A");
        assertEquals(
                2.0,
                ((Number) asq.getProducts()
                                .get("Car")
                                .getAttributes()
                                .get("cost")
                                .getValueObject())
                        .doubleValue());
        assertEquals(
                1.0,
                ((Number) asq.getProducts()
                                .get("Car")
                                .getAttributes()
                                .get("free text")
                                .getValueObject())
                        .doubleValue());
        assertEquals(3.5, ((Number) a.getAttributes().get("cost").getValueObject()).doubleValue());
        assertEquals(true, a.getAttributes().get("electric").getValueObject());
        assertEquals("dark red", a.getAttributes().get("colour").getValueObject());
        // The name of a product, a list and an attribute with a second type are not possible
        assertEquals("A", a.getName());
        assertFalse(asq.getDefinedAttributes().containsKey("sizes"));
        assertNull(valueOf(asq.getProducts().get("B"), "colour"));
        assertNull(valueOf(asq.getProducts().get("B"), "cost"));
    }

    private Object valueOf(Product product, String attribute) {
        return product.getAttributes().containsKey(attribute)
                ? product.getAttributes().get(attribute).getValueObject()
                : null;
    }

    @Test
    void deltaFileComesBackOnlyWhereItWasGiven() throws Exception {
        FeatureModel back = plugin.getTransformer()
                .transform(
                        transform(
                                "features",
                                "    Car",
                                "        optional",
                                "            A {deltaFile 'a.delta'}",
                                "            B"),
                        "Model");
        assertEquals(
                "a.delta",
                back.getFeatureMap().get("A").getAttributes().get("deltaFile").getValue());
        assertFalse(back.getFeatureMap().get("B").getAttributes().containsKey("deltaFile"));
    }

    @Test
    void featureTypesAndCardinalitiesAreLost() throws Exception {
        AssemblySequence asq = transform(
                "features",
                "    Car",
                "        optional",
                "            Integer Speed",
                "            Wheel cardinality [1..4]");
        assertEquals(
                Set.of("Car", "Speed", "Wheel", "Car_product"),
                asq.getProducts().keySet());
    }
}
