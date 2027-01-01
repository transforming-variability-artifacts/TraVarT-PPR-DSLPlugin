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

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.logicng.datastructures.Assignment;
import org.logicng.datastructures.Tristate;
import org.logicng.formulas.CType;
import org.logicng.formulas.Formula;
import org.logicng.formulas.FormulaFactory;
import org.logicng.formulas.Variable;
import org.logicng.solvers.MiniSat;

/** Finds the configurations of a UVL model with a SAT solver. */
public class UvlConfigurations {

    private final FormulaFactory factory = new FormulaFactory();
    private final MiniSat solver = MiniSat.miniSat(factory);

    public UvlConfigurations(FeatureModel model) {
        solver.add(literal(model.getRootFeature()));
        addGroups(model.getRootFeature());
        model.getConstraints()
                .forEach(constraint -> solver.add(TraVarTUtils.buildFormulaFromConstraint(constraint, factory)));
    }

    private Variable literal(Feature feature) {
        return factory.variable(feature.getFeatureName());
    }

    private void addGroups(Feature parent) {
        for (Group group : parent.getChildren()) {
            List<Variable> children =
                    group.getFeatures().stream().map(this::literal).toList();
            children.forEach(child -> solver.add(factory.implication(child, literal(parent))));
            switch (group.GROUPTYPE) {
                case MANDATORY -> children.forEach(child -> solver.add(factory.implication(literal(parent), child)));
                case OR -> solver.add(factory.implication(literal(parent), factory.or(children)));
                case ALTERNATIVE -> {
                    solver.add(factory.implication(literal(parent), factory.or(children)));
                    solver.add(factory.amo(children));
                }
                case GROUP_CARDINALITY -> {
                    addCardinality(
                            literal(parent), children, group.getCardinality().lower, group.getCardinality().upper);
                }
                default -> {
                    // Nothing to add for optional features
                }
            }
            group.getFeatures().forEach(this::addGroups);
        }
    }

    /** Without the parent, no child is selected. So the maximum does not need the parent. */
    private void addCardinality(Variable parent, List<Variable> children, int lower, int upper) {
        solver.add(factory.cc(CType.LE, upper, children));
        // Every group without enough features contains only features that are not selected
        for (int part = 0; part < 1 << children.size(); part++) {
            int selection = part;
            List<Variable> others = children.stream()
                    .filter(child -> (selection >> children.indexOf(child) & 1) == 0)
                    .toList();
            if (Integer.bitCount(part) < lower) {
                solver.add(factory.implication(parent, factory.or(others)));
            }
        }
    }

    /** Returns whether there is a configuration with some features, and without others. */
    public boolean isPossible(Collection<String> selected, Collection<String> notSelected) {
        return solver.sat(Stream.concat(
                                selected.stream().map(factory::variable),
                                notSelected.stream().map(name -> factory.literal(name, false)))
                        .toList())
                == Tristate.TRUE;
    }

    /** Returns the configurations up to a limit, only with the given features. */
    Set<Set<String>> of(Collection<String> features, int limit) {
        List<Variable> variables = features.stream().map(factory::variable).toList();
        Set<Set<String>> configurations = new HashSet<>();
        while (configurations.size() < limit && solver.sat() == Tristate.TRUE) {
            Assignment configuration = solver.model(variables);
            configurations.add(configuration.positiveVariables().stream()
                    .map(Variable::name)
                    .collect(Collectors.toSet()));
            List<Formula> another = new ArrayList<>();
            variables.forEach(variable ->
                    another.add(configuration.evaluateLit(variable) ? variable.negate() : (Formula) variable));
            solver.add(factory.or(another));
        }
        return configurations;
    }
}
