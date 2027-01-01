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

import at.jku.cps.travart.core.common.IStatistics;
import at.sqi.ppr.model.AssemblySequence;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class PprDslStatisticsTest {

    private final PPRDSLIPluginImpl plugin = new PPRDSLIPluginImpl();
    private final IStatistics<AssemblySequence> statistics = plugin.getStatistics();

    private AssemblySequence read(String file) throws Exception {
        return plugin.getDeserializer().deserializeFromFile(Path.of("src/test/resources", file));
    }

    @Test
    void elementsOfAllKindsAreCounted() throws Exception {
        // 6 products, 4 processes, 4 resources
        assertEquals(14, statistics.getVariabilityElementsCount(read("car.dsl")));
        // 12 products, 13 processes, 3 resources
        assertEquals(28, statistics.getVariabilityElementsCount(read("cpps-var-case-studies/truck.dsl")));
    }

    @Test
    void constraintsOfAllKindsAreCounted() throws Exception {
        // 3 at products, 3 at processes, 2 at resources, 1 for the whole model
        assertEquals(9, statistics.getConstraintsCount(read("car.dsl")));
    }

    @Test
    void emptyModelHasNoElements() {
        assertEquals(0, statistics.getVariabilityElementsCount(new AssemblySequence()));
        assertEquals(0, statistics.getConstraintsCount(new AssemblySequence()));
    }
}
