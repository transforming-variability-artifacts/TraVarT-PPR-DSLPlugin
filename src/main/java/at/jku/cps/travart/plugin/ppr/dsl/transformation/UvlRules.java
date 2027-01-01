/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Everything that a UVL model says about its configurations.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.EquivalenceConstraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.logicng.datastructures.Assignment;
import org.logicng.formulas.FType;
import org.logicng.formulas.Formula;
import org.logicng.formulas.FormulaFactory;

/**
 * Writes the groups and the constraints of a model in the same way, so that two
 * models can be compared. For example, a mandatory feature B below A is the same
 * as an optional one with the constraint <code>A => B</code>.
 */
class UvlRules {

    private final FormulaFactory factory;
    private final Set<String> alwaysSelected;
    private final Assignment selection;
    private final List<Constraint> rules = new ArrayList<>();
    private final Set<Formula> known = new HashSet<>();
    /** The known parts with several alternatives by their first one, because searching all is slow. */
    private final Map<Formula, List<Formula>> choices = new HashMap<>();

    /**
     * @param model          the model
     * @param alwaysSelected the features that are not part of the rules, because they
     *                       are always selected
     * @param factory        the same one for all models that are compared
     */
    UvlRules(final FeatureModel model, final Set<String> alwaysSelected, final FormulaFactory factory) {
        this.factory = factory;
        this.alwaysSelected = alwaysSelected;
        selection = new Assignment(
                alwaysSelected.stream().map(name -> factory.literal(name, true)).toList());
        addGroups(model.getRootFeature());
        model.getConstraints().forEach(this::add);
    }

    private void addGroups(final Feature parent) {
        for (final Group group : parent.getChildren()) {
            for (final Feature child : group.getFeatures()) {
                add(requires(child.getFeatureName(), parent.getFeatureName()));
            }
            new GroupCardinality(
                            alwaysSelected.contains(parent.getFeatureName()) ? null : parent.getFeatureName(), group)
                    .toConstraints()
                    .forEach(this::add);
            group.getFeatures().forEach(this::addGroups);
        }
    }

    private void add(final Constraint rule) {
        if (!isLogical(rule)) {
            rules.add(rule);
            return;
        }
        boolean isNew = false;
        for (final Formula part : split(rule)) {
            if (known.add(part)) {
                isNew = true;
                if (part.type() == FType.OR) {
                    choices.computeIfAbsent(part.iterator().next(), first -> new ArrayList<>())
                            .add(part);
                }
            }
        }
        if (isNew) {
            rules.add(rule);
        }
    }

    private Constraint requires(final String name, final String required) {
        return new ImplicationConstraint(TraVarTUtils.createLiteral(name), TraVarTUtils.createLiteral(required));
    }

    /** Constraints with numbers or texts cannot be compared. */
    private boolean isLogical(final Constraint rule) {
        return rule instanceof LiteralConstraint
                || !rule.getConstraintSubParts().isEmpty()
                        && rule.getConstraintSubParts().stream().allMatch(this::isLogical);
    }

    /** <code>A & (B | C)</code> are two parts, <code>A</code> and <code>B | C</code>. */
    private List<Formula> split(final Constraint rule) {
        final Formula formula = toFormula(rule).nnf().restrict(selection).nnf();
        return switch (formula.type()) {
            case TRUE -> List.of();
            case AND -> formula.stream().toList();
            default -> List.of(formula);
        };
    }

    /** The PPR-DSL has no equivalence, so it is always written as two implications. */
    private Formula toFormula(final Constraint rule) {
        return switch (rule) {
            case EquivalenceConstraint c ->
                factory.and(
                        factory.implication(toFormula(c.getLeft()), toFormula(c.getRight())),
                        factory.implication(toFormula(c.getRight()), toFormula(c.getLeft())));
            case ImplicationConstraint c -> factory.implication(toFormula(c.getLeft()), toFormula(c.getRight()));
            case AndConstraint c ->
                factory.and(c.getChildren().stream().map(this::toFormula).toList());
            case OrConstraint c ->
                factory.or(c.getChildren().stream().map(this::toFormula).toList());
            case NotConstraint c -> factory.not(toFormula(c.getContent()));
            case ParenthesisConstraint c -> toFormula(c.getContent());
            default -> TraVarTUtils.buildFormulaFromConstraint(rule, factory);
        };
    }

    /** Returns the groups and constraints, without repetitions. */
    List<Constraint> getRules() {
        return rules;
    }

    /** Returns whether the model says the same, maybe with several rules. */
    boolean contains(final Constraint rule) {
        return isLogical(rule) && split(rule).stream().allMatch(part -> known.contains(part) || isWeaker(part));
    }

    /** <code>A => B | C</code> says nothing new if <code>A => B</code> is known. */
    private boolean isWeaker(final Formula part) {
        if (part.type() != FType.OR) {
            return false;
        }
        final Set<Formula> alternatives = new HashSet<>(part.stream().toList());
        return alternatives.stream()
                .anyMatch(alternative -> known.contains(alternative)
                        || choices.getOrDefault(alternative, List.of()).stream()
                                .anyMatch(other -> other.stream().allMatch(alternatives::contains)));
    }

    boolean containsRequires(final String name, final String required) {
        return contains(requires(name, required));
    }
}
