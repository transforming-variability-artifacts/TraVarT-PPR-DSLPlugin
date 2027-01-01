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
package at.jku.cps.travart.plugin.ppr.dsl.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import at.jku.cps.travart.core.factory.impl.CoreModelFactory;
import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.jku.cps.travart.plugin.ppr.dsl.exception.ParserException;
import at.jku.cps.travart.plugin.ppr.dsl.io.PprDslDeserializer;
import at.jku.cps.travart.plugin.ppr.dsl.io.PprDslFormat;
import de.vill.model.FeatureModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ConstraintDefinitionParserTest {

    private ConstraintDefinitionParser parser;

    @BeforeEach
    void createParser() throws Exception {
        FeatureModel model = CoreModelFactory.getInstance().create();
        for (String name : new String[] {"A", "B", "C", "D"}) {
            TraVarTUtils.addFeature(model, CoreModelFactory.getInstance().createFeature(name));
        }
        parser = new ConstraintDefinitionParser(
                model, new PprDslDeserializer().deserialize("""
				Product "A": { name: "A" }
				Product "B": { name: "B" }
				Product "Small": { name: "Small", requires: [ "A" ] }
				Product "Large": { name: "Large", requires: [ "A", "B" ] }
				Product "Set": { name: "Set", requires: [ "Small", "B" ] }
				Product "Empty": { name: "Empty" }
				""", PprDslFormat.DSL_FORMAT));
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = ';',
            value = {
                "A, B -> A implies B; A => B",
                "A, B -> A implies not B; A => !(B)",
                "A, B, C -> A or B implies C; A | B => C",
                "A, B, C -> A implies (B or C); A => (B | C)",
                "A, B, C -> A and B or C; A & B | C",
                "A, B, C -> A implies ( not B and not C); A => (!(B) & !(C))",
                "A, B, C -> (A implies B) and (A implies C); (A => B) & (A => C)",
                "A implies B; A => B",
                "A -> not not A; !(!(A))"
            })
    void definitionIsRead(String definition, String expected) {
        assertEquals(expected, parser.parse(definition).toString());
    }

    @ParameterizedTest
    @CsvSource(
            delimiter = ';',
            value = {
                "Small, C -> Small implies C; A => C",
                "Large, C -> Large implies C; (A & B) => C",
                "Set, C -> Set implies C; (A & B) => C"
            })
    void completeProductIsReplacedByItsParts(String definition, String expected) {
        assertEquals(expected, parser.parse(definition).toString());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "A, X -> A implies X",
                "A -> A implies",
                "A, B -> A B",
                "A, B -> (A implies B",
                "A -> ",
                "",
                "A, B -> A implies B)",
                "A -> A > 5",
                "A, Empty -> Empty implies A"
            })
    void invalidDefinitionIsReported(String definition) {
        assertThrows(ParserException.class, () -> parser.parse(definition));
    }
}
