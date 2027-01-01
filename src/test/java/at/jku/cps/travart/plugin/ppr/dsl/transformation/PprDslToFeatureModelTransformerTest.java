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
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.jku.cps.travart.plugin.ppr.dsl.UvlConfigurations;
import at.jku.cps.travart.plugin.ppr.dsl.io.PprDslDeserializer;
import at.jku.cps.travart.plugin.ppr.dsl.io.PprDslFormat;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group.GroupType;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** What becomes of the products, processes and resources of car.dsl in UVL. */
class PprDslToFeatureModelTransformerTest {

    private FeatureModel uvl;

    @BeforeEach
    void transformCar() throws Exception {
        uvl = new PprModelTransformerImpl()
                .transform(
                        new PprDslDeserializer().deserializeFromFile(Path.of("src/test/resources/car.dsl")), "Factory");
    }

    private Feature feature(String name) {
        return uvl.getFeatureMap().get(name);
    }

    private List<String> constraints() {
        return uvl.getOwnConstraints().stream().map(Object::toString).toList();
    }

    @Test
    void everyElementBecomesAFeature() {
        // Car is a complete product, only its parts become features
        assertEquals(
                Set.of(
                        "Factory",
                        "product",
                        "Engine",
                        "Gas",
                        "Electric",
                        "Radio",
                        "Kit",
                        "resource",
                        "Robot",
                        "RobotA",
                        "RobotB",
                        "Press",
                        "process",
                        "Mount",
                        "MountGas",
                        "MountElectric",
                        "Paint"),
                uvl.getFeatureMap().keySet());
    }

    @ParameterizedTest
    @CsvSource({
        "product, Factory",
        "Engine, product",
        "Gas, Engine",
        "Electric, Engine",
        "Radio, product",
        "Kit, product",
        "resource, Factory",
        "Robot, resource",
        "RobotA, Robot",
        "Press, resource",
        "process, Factory",
        "Mount, process",
        "MountGas, Mount",
        "Paint, process"
    })
    void implementedElementIsTheParent(String child, String parent) {
        assertEquals(parent, feature(child).getParentFeature().getFeatureName());
    }

    @Test
    void abstractElementsStayAbstract() {
        assertTrue(TraVarTUtils.isAbstract(feature("Engine")));
        assertTrue(TraVarTUtils.isAbstract(feature("Robot")));
        assertTrue(TraVarTUtils.isAbstract(feature("Mount")));
        assertFalse(TraVarTUtils.isAbstract(feature("Gas")));
    }

    @Test
    void requirementsBecomeConstraints() {
        assertTrue(
                constraints()
                        .containsAll(List.of(
                                // Product, resource and process
                                "Radio => Electric",
                                "RobotB => Press",
                                "Paint => MountElectric",
                                // Kit implements two products, so only one of them could be the parent
                                "Kit => Radio",
                                // A process requires its resource
                                "MountGas => RobotA")),
                () -> constraints().toString());
    }

    @Test
    void abstractElementNeedsAnImplementation() {
        assertEquals(Set.of(GroupType.OR), groupsBelow("Robot"));
        assertEquals(Set.of(GroupType.OR), groupsBelow("Mount"));
        // Kit also implements the engine, but it is not below it
        assertEquals(Set.of(GroupType.OPTIONAL), groupsBelow("Engine"));
        assertTrue(
                constraints().containsAll(List.of("Engine => (Gas | Electric) | Kit", "RobotB => !(RobotA)")),
                () -> constraints().toString());
    }

    @Test
    void implementationOfSeveralElementsIsNotBelowThem() throws Exception {
        uvl = transform("""
				Resource "Gripper": { name: "Gripper", isAbstract: true }
				Resource "Welder": { name: "Welder", isAbstract: true }
				Resource "R1": { name: "R1", implements: [ "Gripper" ] }
				Resource "R2": { name: "R2", implements: [ "Gripper", "Welder" ] }
				""");
        assertEquals("resource", feature("R2").getParentFeature().getFeatureName());
        assertTrue(
                constraints()
                        .containsAll(List.of("Gripper => R1 | R2", "Welder => R2", "R2 => Gripper", "R2 => Welder")),
                () -> constraints().toString());
    }

    private Set<GroupType> groupsBelow(String name) {
        return feature(name).getChildren().stream()
                .map(group -> group.GROUPTYPE)
                .collect(Collectors.toSet());
    }

    @Test
    void optionalImplementationStaysOptionalBesideAMandatoryOne() throws Exception {
        uvl = transform("""
				Attribute "partialProduct": { description: "", defaultValue: "false", type: "String" }
				Product "Barrel": { name: "Barrel", isAbstract: true, partialProduct: "true" }
				Product "Barrel1": { name: "Barrel1", partialProduct: "true", implements: [ "Barrel" ] }
				Product "Barrel2": { name: "Barrel2", partialProduct: "true", implements: [ "Barrel" ] }
				Product "Fork": { name: "Fork", isAbstract: true, requires: [ "Barrel1" ] }
				""");
        assertEquals(Set.of(GroupType.MANDATORY, GroupType.OPTIONAL), groupsBelow("Barrel"));
    }

    @Test
    void abstractElementWithoutImplementationsCanBeUsed() throws Exception {
        uvl = transform("""
				Resource "Robot": { name: "Robot", isAbstract: true }
				Process "Paint": { name: "Paint", resources: [ { resourceId: "Robot" } ] }
				""");
        assertEquals(List.of("Paint => Robot"), constraints());
    }

    @Test
    void processRequiresItsInputProducts() {
        assertTrue(
                constraints().containsAll(List.of("MountGas => Gas", "MountElectric => Radio")),
                () -> constraints().toString());
    }

    @Test
    void elementWithAContradictionStaysButCannotBeUsed() throws Exception {
        uvl = transform("""
				Attribute "partialProduct": { description: "", defaultValue: "false", type: "String" }
				Product "A": { name: "A", partialProduct: "true" }
				Product "B": { name: "B", partialProduct: "true", excludes: [ "A" ] }
				Process "BuildA": { name: "BuildA", inputs: [ { productId: "A" } ] }
				Process "BuildB": { name: "BuildB", inputs: [ { productId: "B" } ], requires: [ "BuildA" ] }
				""");
        UvlConfigurations configurations = new UvlConfigurations(uvl);
        assertTrue(configurations.isPossible(List.of("BuildA"), List.of()));
        assertTrue(uvl.getFeatureMap().containsKey("BuildB"));
        assertFalse(configurations.isPossible(List.of("BuildB"), List.of()));
    }

    @Test
    void partThatEveryProductNeedsIsMandatory() {
        assertTrue(TraVarTUtils.isMandatory(feature("Engine")));
        assertFalse(TraVarTUtils.isMandatory(feature("Radio")));
    }

    @Test
    void visibilityNamesProductsAndProcesses() {
        assertEquals(
                "isSelected(Electric) &&  isSelected(Radio) &&  isSelected(Mount)",
                TraVarTUtils.getAttributeValue(feature("MountElectric"), "visibility"));
        assertEquals(false, TraVarTUtils.getAttributeValue(feature("Mount"), "visibility"));
    }

    @Test
    void onlyAttributesOfTheModelAreWritten() {
        Set<String> attributes = uvl.getFeatureMap().values().stream()
                .flatMap(feature -> feature.getAttributes().keySet().stream())
                .collect(Collectors.toSet());
        assertEquals(Set.of("abstract", "visibility"), attributes);
    }

    private FeatureModel transform(String text) throws Exception {
        return new PprModelTransformerImpl()
                .transform(new PprDslDeserializer().deserialize(text, PprDslFormat.DSL_FORMAT), "Factory");
    }

    @Test
    void productThatAPartNeedsIsAPart() throws Exception {
        uvl = transform("""
				Attribute "partialProduct": { description: "", defaultValue: "false", type: "String" }
				Product "Filter": { name: "Filter", partialProduct: "true", children: [ "Hull" ], requires: [ "Hull" ] }
				Product "Hull": { name: "Hull" }
				""");
        assertEquals("Filter", feature("Hull").getParentFeature().getFeatureName());
    }

    @Test
    void onlyPartsOfAllProductsAreMandatory() throws Exception {
        uvl = transform("""
				Attribute "partialProduct": { description: "", defaultValue: "false", type: "String" }
				Product "Seat": { name: "Seat", partialProduct: "true" }
				Product "Motor": { name: "Motor", partialProduct: "true" }
				Product "Bike": { name: "Bike", isAbstract: true, requires: [ "Seat" ] }
				Product "EBike": { name: "EBike", isAbstract: true, implements: [ "Bike" ], requires: [ "Motor" ] }
				Product "City": { name: "City", implements: [ "Bike" ] }
				Product "ECity": { name: "ECity", implements: [ "EBike" ] }
				""");
        assertTrue(TraVarTUtils.isMandatory(feature("Seat")));
        assertFalse(TraVarTUtils.isMandatory(feature("Motor")));
    }

    @Test
    void childOfSeveralPartsStaysBelowTheRoot() throws Exception {
        uvl = transform("""
				Attribute "partialProduct": { description: "", defaultValue: "false", type: "String" }
				Product "Screw": { name: "Screw", partialProduct: "true" }
				Product "Door": { name: "Door", partialProduct: "true", children: [ "Screw" ], requires: [ "Screw" ] }
				Product "Roof": { name: "Roof", partialProduct: "true", children: [ "Screw" ], requires: [ "Screw" ] }
				""");
        assertEquals("product", feature("Screw").getParentFeature().getFeatureName());
        assertTrue(constraints().containsAll(List.of("Door => Screw", "Roof => Screw")));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                // B does not exist
                "Product \"A\": { name: \"A\" }\nConstraint \"C\": { definition: \"A, B -> A implies B\" }",
                // The same name for two elements
                "Resource \"A\": { name: \"A\" }\nProcess \"A\": { name: \"A\" }"
            })
    void modelThatWouldLoseSomethingIsReported(String text) {
        assertThrows(NotSupportedVariabilityTypeException.class, () -> transform(text));
    }
}
