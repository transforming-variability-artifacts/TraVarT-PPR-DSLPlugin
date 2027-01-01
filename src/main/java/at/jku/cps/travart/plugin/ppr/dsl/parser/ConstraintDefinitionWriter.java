/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Writes UVL constraints as constraints of a PPR-DSL model.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.parser;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.EquivalenceConstraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The counterpart of {@link ConstraintDefinitionParser}. The result starts with
 * the names that are used, e.g., <code>A, B -> A implies not B</code>.
 */
public class ConstraintDefinitionWriter {

    // From weak to strong, a weaker operator needs parentheses inside a stronger one
    private static final int IMPLIES = 1;
    private static final int OR = 2;
    private static final int AND = 3;
    private static final int NOT = 4;

    private static final Set<String> KEYWORDS = Set.of(
            ConstraintDefinitionParser.IMPLIES,
            ConstraintDefinitionParser.OR,
            ConstraintDefinitionParser.AND,
            ConstraintDefinitionParser.NOT);

    private final Set<String> features;

    /** @param features the names that a constraint can use */
    public ConstraintDefinitionWriter(final Set<String> features) {
        this.features = features;
    }

    /**
     * Returns nothing if the PPR-DSL cannot express a part of the constraint, for
     * example numbers.
     */
    public Optional<String> write(final Constraint constraint) {
        final Set<String> names = new LinkedHashSet<>();
        return write(constraint, 0, names)
                .map(text -> String.join(ConstraintDefinitionParser.DELIMITER + " ", names) + " "
                        + ConstraintDefinitionParser.DEFINITION_ARROW + " " + text);
    }

    private Optional<String> write(final Constraint constraint, final int outer, final Set<String> names) {
        return switch (constraint) {
            case LiteralConstraint c -> writeName(c, names);
            case ParenthesisConstraint c -> write(c.getContent(), outer, names);
            case NotConstraint c ->
                write(c.getContent(), NOT, names).map(text -> ConstraintDefinitionParser.NOT + " " + text);
            case AndConstraint c -> join(c.getChildren(), ConstraintDefinitionParser.AND, AND, outer, names);
            case OrConstraint c -> join(c.getChildren(), ConstraintDefinitionParser.OR, OR, outer, names);
            case ImplicationConstraint c ->
                join(List.of(c.getLeft(), c.getRight()), ConstraintDefinitionParser.IMPLIES, IMPLIES, outer, names);
            case EquivalenceConstraint c ->
                write(
                        new AndConstraint(
                                new ImplicationConstraint(c.getLeft(), c.getRight()),
                                new ImplicationConstraint(c.getRight(), c.getLeft())),
                        outer,
                        names);
            default -> Optional.empty();
        };
    }

    private Optional<String> writeName(final LiteralConstraint literal, final Set<String> names) {
        final String name = TraVarTUtils.getLiteralName(literal);
        if (!features.contains(name)
                || KEYWORDS.contains(name)
                || name.contains(ConstraintDefinitionParser.DEFINITION_ARROW)) {
            return Optional.empty();
        }
        names.add(name);
        return Optional.of(name);
    }

    private Optional<String> join(
            final Collection<Constraint> parts,
            final String operator,
            final int strength,
            final int outer,
            final Set<String> names) {
        if (parts.size() == 1) {
            return write(parts.iterator().next(), outer, names);
        }
        final List<String> texts = parts.stream()
                .map(part -> write(part, strength, names))
                .flatMap(Optional::stream)
                .toList();
        if (texts.size() < parts.size()) {
            return Optional.empty();
        }
        final String text = texts.stream().collect(Collectors.joining(" " + operator + " "));
        return Optional.of(
                outer >= strength
                        ? ConstraintDefinitionParser.OPEN_PARENTHESIS
                                + text
                                + ConstraintDefinitionParser.CLOSE_PARENTHESIS
                        : text);
    }
}
