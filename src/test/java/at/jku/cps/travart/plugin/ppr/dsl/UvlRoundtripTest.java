/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Tests the round trip from UVL to PPR-DSL and back.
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

import at.jku.cps.travart.core.common.IModelTransformer.STRATEGY;
import at.jku.cps.travart.plugin.ppr.dsl.io.PprDslFormat;
import at.sqi.ppr.model.AssemblySequence;
import de.vill.main.UVLModelFactory;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group.GroupType;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The rules are described in the section Metadata of docs/UVLToPprDsl.md. */
class UvlRoundtripTest {

    private static final int LIMIT = 10_000;

    private static final String CAR = """
			features
			    Car {cost 2, note 'a "new" car & more', sizes [1, 2]}
			        mandatory
			            Body
			            Wheel cardinality [1..4]
			        or
			            Gas
			            "Electric engine" {cost 3.5, power {max 100}}
			        or
			            Red
			            Blue
			            Green
			        optional
			            Extra {abstract true}
			                optional
			                    Integer Speed
			                [1..2]
			                    Radio
			                    Navigation
			                    Antenna
			constraints
			    Radio => Antenna
			    Red => !Radio
			    Gas <=> Blue
			    Radio | !(Green & Navigation)
			    Speed > 100
			""";

    private final PPRDSLIPluginImpl plugin = new PPRDSLIPluginImpl();

    private String normalize(String uvl) {
        return new UVLModelFactory().parse(uvl).toString();
    }

    private AssemblySequence read(String text) throws Exception {
        return plugin.getDeserializer().deserialize(text, PprDslFormat.DSL_FORMAT);
    }

    private String toPprDsl(String uvl) throws Exception {
        return plugin.getSerializer()
                .serialize(plugin.getTransformer()
                        .transform(new UVLModelFactory().parse(uvl), "car", STRATEGY.ROUNDTRIP, false));
    }

    private String toUvl(String pprDsl) throws Exception {
        return normalize(plugin.getTransformer()
                .transform(read(pprDsl), "car", STRATEGY.ROUNDTRIP, false)
                .toString());
    }

    /** Checks that the text exists, so that a test does not work with the unchanged model. */
    private String replace(String text, String old, String replacement) {
        assertTrue(text.contains(old), old + " is missing in " + text);
        return text.replace(old, replacement);
    }

    /** The restored model has the same configurations as the changed PPR-DSL model with ONE_WAY. */
    private FeatureModel assertSameConfigurations(String pprDsl) throws Exception {
        FeatureModel restored = new UVLModelFactory().parse(replace(toUvl(pprDsl), "Speed > 100", ""));
        FeatureModel oneWay = plugin.getTransformer().transform(read(pprDsl), "Factory");
        Set<String> features = new TreeSet<>(restored.getFeatureMap().keySet());
        Set<Set<String>> restoredOnes = new UvlConfigurations(restored).of(features, LIMIT);
        features.retainAll(oneWay.getFeatureMap().keySet());
        assertEquals(new UvlConfigurations(oneWay).of(features, LIMIT), restoredOnes);
        return restored;
    }

    private GroupType typeOf(FeatureModel model, String feature) {
        return model.getFeatureMap().get(feature).getParentGroup().GROUPTYPE;
    }

    private String parentOf(FeatureModel model, String feature) {
        return model.getFeatureMap().get(feature).getParentFeature().getFeatureName();
    }

    @Test
    void unchangedModelComesBack() throws Exception {
        assertEquals(normalize(CAR), toUvl(toPprDsl(CAR)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"product", "process", "and", "x -> y", "#", "#product", "uvlGroup", "Car_product"})
    void unusualNamesComeBack(String name) throws Exception {
        String uvl = CAR.replace("Radio", "\"" + name + "\"");
        assertEquals(normalize(uvl), toUvl(toPprDsl(uvl)));
    }

    @Test
    void abstractFeatureThatIsNotAbstractInThePprDslComesBack() throws Exception {
        String uvl = "features\n\tCar\n\t\toptional\n\t\t\tBody {abstract true}\n\t\t\t\toptional\n\t\t\t\t\tDoor\n";
        String pprDsl = toPprDsl(uvl);
        assertFalse(read(pprDsl).getProducts().get("Body").isAbstract());
        assertEquals(normalize(uvl), toUvl(pprDsl));
    }

    @Test
    void onlyRoundtripUsesMetadata() throws Exception {
        assertFalse(plugin.getSerializer()
                .serialize(plugin.getTransformer().transform(new UVLModelFactory().parse(CAR), "car"))
                .contains("uvl"));
        assertTrue(plugin.getTransformer()
                .transform(read(toPprDsl(CAR)), "Factory")
                .getFeatureMap()
                .containsKey("product"));
    }

    @Test
    void newProductIsAFeature() throws Exception {
        FeatureModel model = assertSameConfigurations(toPprDsl(CAR) + """
				Product "Seat": { name: "Seat", partialProduct: "true", implements: [ "Body" ], cost: 7.0 }
				Product "Trailer": { name: "Trailer", partialProduct: "true", requires: [ "Gas" ] }
				""");
        assertEquals("Body", parentOf(model, "Seat"));
        assertEquals(
                7L,
                model.getFeatureMap().get("Seat").getAttributes().get("cost").getValue());
        assertEquals("Car", parentOf(model, "Trailer"));
    }

    @Test
    void removedRequiresMakesTheFeatureOptional() throws Exception {
        String pprDsl = toPprDsl(CAR)
                .replaceFirst("requires: \\[\"Body\",\"Wheel\"\\]", "requires: [\"Wheel\"]")
                .replaceFirst("requires: \\[\"Car\",\"Body\",\"Wheel\"\\]", "requires: [\"Car\",\"Wheel\"]");
        FeatureModel model = assertSameConfigurations(pprDsl);
        assertEquals(GroupType.OPTIONAL, typeOf(model, "Body"));
        assertEquals(GroupType.MANDATORY, typeOf(model, "Wheel"));
    }

    @Test
    void removedConstraintOfAGroupMakesItOptional() throws Exception {
        String pprDsl =
                replace(toPprDsl(CAR), "Car implies Red or Blue or Green", "Car implies Red or Blue or Green or Gas");
        FeatureModel model = assertSameConfigurations(pprDsl);
        assertEquals(GroupType.OPTIONAL, typeOf(model, "Red"));
        assertEquals(GroupType.OR, typeOf(model, "Gas"));
    }

    @Test
    void removedConstraintsAreRemoved() throws Exception {
        String uvl = toUvl(replace(
                replace(toPprDsl(CAR), "requires: [\"Antenna\"]", "requires: []"),
                "(Gas implies Blue) and (Blue implies Gas)",
                "Gas implies Gas"));
        assertFalse(uvl.contains("Radio => Antenna"), uvl);
        assertFalse(uvl.contains("<=>"), uvl);
        // The PPR-DSL cannot express it, so nobody can have removed it there
        assertTrue(uvl.contains("Speed > 100"), uvl);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Red, Gas -> Red implies not Gas", "Red, Blue -> not Red or Blue", "Extra -> Extra"})
    void newConstraintIsAdded(String definition) throws Exception {
        assertSameConfigurations(toPprDsl(CAR) + "Constraint \"New\": { definition: \"" + definition + "\" }\n");
    }

    @Test
    void movedProductIsBelowTheNewOne() throws Exception {
        String pprDsl = toPprDsl(CAR);
        int start = pprDsl.indexOf("Product \"Antenna\"");
        String antenna = pprDsl.substring(start, pprDsl.indexOf("\n}\n", start));
        FeatureModel model = assertSameConfigurations(
                replace(pprDsl, antenna, replace(antenna, "implements: [\"Extra\"]", "implements: [\"Body\"]")));
        assertEquals("Body", parentOf(model, "Antenna"));
    }

    @Test
    void changedAttributesAreTransferred() throws Exception {
        Feature car = new UVLModelFactory()
                .parse(toUvl(replace(toPprDsl(CAR), "cost: 2.0", "cost: 4.0").replaceFirst("\\tcost: 3.5,\\n", "")))
                .getRootFeature();
        assertEquals(4L, car.getAttributes().get("cost").getValue());
        Feature electric = car.getChildren().stream()
                .flatMap(group -> group.getFeatures().stream())
                .filter(feature -> "Electric engine".equals(feature.getFeatureName()))
                .findFirst()
                .orElseThrow();
        assertNull(electric.getAttributes().get("cost"));
        assertTrue(electric.getAttributes().containsKey("power"));
    }

    @Test
    void changedIsAbstractIsTransferred() throws Exception {
        String uvl = toUvl(
                replace(toPprDsl(CAR), "isAbstract: true,\n\tpartialProduct", "isAbstract: false,\n\tpartialProduct"));
        assertFalse(uvl.contains("Extra {abstract true}"), uvl);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "Resource \"Robot\": { name: \"Robot\" }",
                "Process \"Paint\": { name: \"Paint\" }",
                "Product \"Car1\": { name: \"Car1\", implements: [ \"Car_product\" ], requires: [ \"Red\" ] }"
            })
    void modelWithNewKindsOfElementsKeepsEverything(String element) throws Exception {
        String pprDsl = toPprDsl(CAR) + element + "\n";
        String uvl = toUvl(pprDsl);
        assertTrue(uvl.contains("pprDsl"));
        // Now it is a PPR-DSL model, and nothing is lost on the way back
        String again = plugin.getSerializer()
                .serialize(plugin.getTransformer()
                        .transform(new UVLModelFactory().parse(uvl), "car", STRATEGY.ROUNDTRIP, false));
        assertEquals(
                new TreeSet<>(List.of(
                                plugin.getSerializer().serialize(read(pprDsl)).split("\n(?=[A-Z])")))
                        .stream().map(String::strip).toList(),
                new TreeSet<>(List.of(again.split("\n(?=[A-Z])")))
                        .stream().map(String::strip).toList());
    }

    @Test
    void unreadableMetadataIsIgnored() throws Exception {
        FeatureModel model = assertSameConfigurations(replace(toPprDsl(CAR), "2.1 or Car", "2.1 xor Car"));
        assertEquals("Car", parentOf(model, "Gas"));
    }
}
