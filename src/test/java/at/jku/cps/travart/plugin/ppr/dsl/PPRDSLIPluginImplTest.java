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
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.jku.cps.travart.core.factory.impl.CoreModelFactory;
import at.sqi.ppr.model.AssemblySequence;
import de.vill.model.FeatureModel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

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
    void bothDirectionsWork() throws Exception {
        FeatureModel model = CoreModelFactory.getInstance().create();
        model.setRootFeature(CoreModelFactory.getInstance().createFeature("Car"));
        AssemblySequence asq = plugin.getTransformer().transform(model, "Car");
        assertTrue(
                plugin.getTransformer().transform(asq, "Model").getFeatureMap().containsKey("Car"));
    }
}
