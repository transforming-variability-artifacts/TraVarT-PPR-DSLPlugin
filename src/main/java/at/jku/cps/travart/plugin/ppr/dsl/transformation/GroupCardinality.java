/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * The constraints for a group with a cardinality.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.OrConstraint;

/**
 * Describes with constraints that a group needs a minimum and a maximum number
 * of features, for example <code>[1..2]</code>.
 *
 * @param parent  the feature above the group
 * @param members the features of the group
 * @param lower   the minimum
 * @param upper   the maximum
 */
record GroupCardinality(String parent, List<String> members, int lower, int upper) {

	private static final Logger LOGGER = LogManager.getLogger();

	/** The bound of a large group can need very many constraints. */
	private static final int MAX_CONSTRAINTS = 4000;

	List<Constraint> toConstraints() {
		if (lower > members.size() || lower > upper) {
			// The group can never be valid, so the feature above it cannot be selected
			return List.of(new NotConstraint(TraVarTUtils.createLiteral(parent)));
		}
		final List<Constraint> constraints = new ArrayList<>();
		// At least 2 of 3: one of every two features
		final int neededIn = members.size() - lower + 1;
		if (lower > 0 && isPossible(neededIn)) {
			subsets(members, neededIn).forEach(part -> constraints.add(
					new ImplicationConstraint(TraVarTUtils.createLiteral(parent), new OrConstraint(literals(part)))));
		}
		// At most 2 of 4: never three features together
		if (upper < members.size() && isPossible(upper + 1)) {
			subsets(members, upper + 1)
					.forEach(part -> constraints.add(new NotConstraint(new AndConstraint(literals(part)))));
		}
		return constraints;
	}

	private Constraint[] literals(final List<String> names) {
		return names.stream().map(TraVarTUtils::createLiteral).toArray(Constraint[]::new);
	}

	private boolean isPossible(final int selected) {
		long number = 1;
		for (int i = 1; i <= Math.min(selected, members.size() - selected) && number <= MAX_CONSTRAINTS; i++) {
			number = number * (members.size() - i + 1) / i;
		}
		if (number > MAX_CONSTRAINTS) {
			LOGGER.warn(
					"The cardinality [{}..{}] of a group below {} needs too many constraints, some wrong configurations are possible",
					lower, upper, parent);
		}
		return number <= MAX_CONSTRAINTS;
	}

	private List<List<String>> subsets(final List<String> elements, final int size) {
		if (size == 0) {
			return List.of(List.of());
		}
		final List<List<String>> subsets = new ArrayList<>();
		for (int i = 0; i <= elements.size() - size; i++) {
			final String first = elements.get(i);
			subsets(elements.subList(i + 1, elements.size()), size - 1)
					.forEach(rest -> subsets.add(Stream.concat(Stream.of(first), rest.stream()).toList()));
		}
		return subsets;
	}
}
