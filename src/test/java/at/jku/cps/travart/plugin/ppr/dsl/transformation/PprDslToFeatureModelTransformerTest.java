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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.jku.cps.travart.plugin.ppr.dsl.io.PprDslDeserializer;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;

/** What becomes of the products, processes and resources of car.dsl in UVL. */
class PprDslToFeatureModelTransformerTest {

	private FeatureModel uvl;

	@BeforeEach
	void transformCar() throws Exception {
		uvl = new PprModelTransformerImpl()
				.transform(new PprDslDeserializer().deserializeFromFile(Path.of("src/test/resources/car.dsl")), "Factory");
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
		assertEquals(Set.of("Factory", "product", "Engine", "Gas", "Electric", "Radio", "Kit", "resource", "Robot",
				"RobotA", "RobotB", "Press", "process", "Mount", "MountGas", "MountElectric", "Paint"),
				uvl.getFeatureMap().keySet());
	}

	@ParameterizedTest
	@CsvSource({"product, Factory", "Engine, product", "Gas, Engine", "Electric, Engine", "Radio, product",
			"Kit, product", "resource, Factory", "Robot, resource", "RobotA, Robot", "Press, resource",
			"process, Factory", "Mount, process", "MountGas, Mount", "Paint, process"})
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
		assertTrue(constraints().containsAll(List.of(
				// Product, resource and process
				"Radio => Electric", "RobotB => Press", "Paint => MountElectric",
				// Kit implements two products, so only one of them could be the parent
				"Kit => Radio",
				// A process requires its resource
				"MountGas => RobotA")), () -> constraints().toString());
	}

	@Test
	void partThatEveryProductNeedsIsMandatory() {
		assertTrue(TraVarTUtils.isMandatory(feature("Engine")));
		assertFalse(TraVarTUtils.isMandatory(feature("Radio")));
	}

	@Test
	void visibilityNamesProductsAndProcesses() {
		assertEquals("isSelected(Electric) &&  isSelected(Radio) &&  isSelected(Mount)",
				TraVarTUtils.getAttributeValue(feature("MountElectric"), "visibility"));
		assertEquals(false, TraVarTUtils.getAttributeValue(feature("Mount"), "visibility"));
	}

	@Test
	void onlyConcreteResourcesHaveInstances() {
		assertEquals("1..2147483647", TraVarTUtils.getAttributeValue(feature("Press"), "InstanceNum"));
		assertFalse(TraVarTUtils.containsAttribute(feature("Robot"), "InstanceNum"));
	}
}
