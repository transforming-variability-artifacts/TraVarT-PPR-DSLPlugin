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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.logicng.datastructures.Assignment;
import org.logicng.formulas.Formula;
import org.logicng.formulas.FormulaFactory;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.LiteralConstraint;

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

	/**
	 * @param model          the model
	 * @param alwaysSelected the features that are not part of the rules, because they
	 *                       are always selected
	 * @param factory        the same one for all models that are compared
	 */
	UvlRules(final FeatureModel model, final Set<String> alwaysSelected, final FormulaFactory factory) {
		this.factory = factory;
		this.alwaysSelected = alwaysSelected;
		selection = new Assignment(alwaysSelected.stream().map(name -> factory.literal(name, true)).toList());
		addGroups(model.getRootFeature());
		model.getConstraints().forEach(this::add);
	}

	private void addGroups(final Feature parent) {
		for (final Group group : parent.getChildren()) {
			for (final Feature child : group.getFeatures()) {
				add(requires(child.getFeatureName(), parent.getFeatureName()));
			}
			new GroupCardinality(alwaysSelected.contains(parent.getFeatureName()) ? null : parent.getFeatureName(), group)
					.toConstraints().forEach(this::add);
			group.getFeatures().forEach(this::addGroups);
		}
	}

	private void add(final Constraint rule) {
		if (!contains(rule)) {
			rules.add(rule);
			if (isLogical(rule)) {
				known.addAll(split(rule));
			}
		}
	}

	private Constraint requires(final String name, final String required) {
		return new ImplicationConstraint(TraVarTUtils.createLiteral(name), TraVarTUtils.createLiteral(required));
	}

	/** Constraints with numbers or texts cannot be compared. */
	private boolean isLogical(final Constraint rule) {
		return rule instanceof LiteralConstraint
				|| !rule.getConstraintSubParts().isEmpty() && rule.getConstraintSubParts().stream().allMatch(this::isLogical);
	}

	/** <code>A & (B | C)</code> are two parts, <code>A</code> and <code>B | C</code>. */
	private List<Formula> split(final Constraint rule) {
		final Formula formula = TraVarTUtils.buildFormulaFromConstraint(rule, factory).nnf().restrict(selection).nnf();
		return switch (formula.type()) {
			case TRUE -> List.of();
			case AND -> formula.stream().toList();
			default -> List.of(formula);
		};
	}

	/** Returns the groups and constraints, without repetitions. */
	List<Constraint> getRules() {
		return rules;
	}

	/** Returns whether the model says the same, maybe with several rules. */
	boolean contains(final Constraint rule) {
		return isLogical(rule) && known.containsAll(split(rule));
	}

	boolean containsRequires(final String name, final String required) {
		return contains(requires(name, required));
	}
}
