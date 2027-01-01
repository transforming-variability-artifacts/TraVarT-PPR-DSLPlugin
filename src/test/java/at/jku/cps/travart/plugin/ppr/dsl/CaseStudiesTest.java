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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import at.jku.cps.travart.plugin.ppr.dsl.transformation.PprElement;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.product.Product;
import de.vill.main.UVLModelFactory;
import de.vill.model.FeatureModel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Transforms the published case studies to UVL. */
class CaseStudiesTest {

    private static final Path FOLDER = Path.of("src/test/resources/cpps-var-case-studies");

    private final PPRDSLIPluginImpl plugin = new PPRDSLIPluginImpl();

    private AssemblySequence read(String name) throws Exception {
        return plugin.getDeserializer().deserializeFromFile(FOLDER.resolve(name + ".dsl"));
    }

    private FeatureModel transform(String name) throws Exception {
        // The command line uses the name of the file
        return plugin.getTransformer().transform(read(name), name + ".dsl");
    }

    /** Collects the parts that a product needs itself, or because of what it implements. */
    private void addParts(Product product, Set<String> parts) {
        if (new PprElement(product).isPartial()) {
            parts.add(product.getId());
        }
        product.getRequires().forEach(required -> addParts(required, parts));
        product.getImplementedProducts().forEach(implemented -> addParts(implemented, parts));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "chesspiece",
                "rockerswitch",
                "shiftfork",
                "truck",
                "waterfilter",
                "waterfilter_without_components"
            })
    void resultCanBeReadAgain(String name) throws Exception {
        FeatureModel uvl = transform(name);
        assertEquals(
                uvl.getFeatureMap().keySet(),
                new UVLModelFactory().parse(uvl.toString()).getFeatureMap().keySet());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "chesspiece",
                "rockerswitch",
                "shiftfork",
                "truck",
                "waterfilter",
                "waterfilter_without_components"
            })
    void everyCompleteProductIsPossible(String name) throws Exception {
        UvlConfigurations configurations = new UvlConfigurations(transform(name));
        for (Product product : read(name).getProducts().values()) {
            if (!new PprElement(product).isPartial() && !product.isAbstract()) {
                Set<String> parts = new HashSet<>();
                addParts(product, parts);
                assertTrue(configurations.isPossible(parts, List.of()), product.getId());
            }
        }
    }

    /** Finds the configurations of the published model, only with the parts that can be built. */
    private Set<Set<String>> publishedConfigurations(String name, int limit) throws Exception {
        return new UvlConfigurations(
                        new UVLModelFactory().parse(Files.readString(FOLDER.resolve("product_" + name + ".uvl"))))
                .of(concreteParts(name), limit);
    }

    private List<String> concreteParts(String name) throws Exception {
        return read(name).getProducts().values().stream()
                .filter(product -> new PprElement(product).isPartial() && !product.isAbstract())
                .map(Product::getId)
                .toList();
    }

    @ParameterizedTest
    @CsvSource({"chesspiece, 6", "shiftfork, 4", "truck, 4", "waterfilter_without_components, 10"})
    void configurationsAreThePublishedOnes(String name, int number) throws Exception {
        Set<Set<String>> configurations = new UvlConfigurations(transform(name)).of(concreteParts(name), 100);
        assertEquals(number, configurations.size());
        assertEquals(publishedConfigurations(name, 100), configurations);
    }

    @Test
    void partsOfRockerswitchNeedTheirImplementations() throws Exception {
        // The published model also has switches with a part "Off", but without a rocker
        UvlConfigurations configurations = new UvlConfigurations(transform("rockerswitch"));
        List<String> parts = concreteParts("rockerswitch");
        for (Set<String> published : publishedConfigurations("rockerswitch", 1000)) {
            List<String> others =
                    parts.stream().filter(part -> !published.contains(part)).toList();
            boolean complete = (!hasOneOf(published, "Off") || hasOneOf(published, "Rocker"))
                    && (!hasOneOf(published, "Rocker") || hasOneOf(published, "Pole"));
            assertEquals(complete, configurations.isPossible(published, others), published.toString());
        }
    }

    private boolean hasOneOf(Set<String> parts, String kind) {
        return parts.stream().anyMatch(part -> part.startsWith(kind));
    }

    @Test
    void processOfOneTruckIsNotUsedForAllTrucks() throws Exception {
        // "Truck1 implies InstallTank", and Truck1 is the truck with the tank
        UvlConfigurations configurations = new UvlConfigurations(transform("truck"));
        assertTrue(configurations.isPossible(List.of("Tank", "InstallTank"), List.of()));
        assertFalse(configurations.isPossible(List.of("Tank"), List.of("InstallTank")));
        assertTrue(configurations.isPossible(List.of("Dumper", "InstallDumper"), List.of()));
        assertFalse(configurations.isPossible(List.of("Tank", "InstallDumper"), List.of()));
    }

    @ParameterizedTest
    @CsvSource({
        "chesspiece, 0",
        "rockerswitch, 0",
        "shiftfork, 0",
        "truck, 0",
        // Processes that require a process for another product, see the README of the case studies
        "waterfilter, 13",
        "waterfilter_without_components, 2"
    })
    void processesCanBeUsed(String name, int contradictions) throws Exception {
        UvlConfigurations configurations = new UvlConfigurations(transform(name));
        List<String> unusable = read(name).getProcesses().keySet().stream()
                .filter(process -> !configurations.isPossible(List.of(process), List.of()))
                .toList();
        assertEquals(contradictions, unusable.size(), unusable.toString());
    }
}
