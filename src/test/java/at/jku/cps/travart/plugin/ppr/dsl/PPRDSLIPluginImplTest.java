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
package at.jku.cps.travart.plugin.ppr.dsl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.core.factory.impl.CoreModelFactory;
import de.vill.model.FeatureModel;

/** What the plugin tells TraVarT about itself. */
class PPRDSLIPluginImplTest {

	private final PPRDSLIPluginImpl plugin = new PPRDSLIPluginImpl();

	@Test
	void pluginIsRegistered() throws Exception {
		// Without this entry, TraVarT does not find the plugin. The compiler writes it.
		String entries = Files.readString(Path.of("target/classes/META-INF/extensions.idx"));
		assertTrue(entries.contains(PPRDSLIPluginImpl.class.getName()));
	}

	@Test
	void languageIsDescribed() {
		assertEquals("PPR-DSL", plugin.getName());
		assertEquals("PPR-DSL", plugin.getAbbreviation());
		assertEquals(List.of(".dsl"), plugin.getSupportedFileExtensions());
		assertEquals(List.of(".dsl"), plugin.getDeserializer().fileExtensions());
		assertEquals(".dsl", plugin.getSerializer().getFileExtension());
	}

	@Test
	void oneWayFromUvlIsNotSupportedYet() {
		FeatureModel model = CoreModelFactory.getInstance().create();
		model.setRootFeature(CoreModelFactory.getInstance().createFeature("Car"));
		assertThrows(NotSupportedVariabilityTypeException.class, () -> plugin.getTransformer().transform(model, "Car"));
	}
}
