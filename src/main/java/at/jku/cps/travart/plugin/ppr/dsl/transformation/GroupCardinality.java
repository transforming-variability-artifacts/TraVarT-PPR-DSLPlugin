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

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import de.vill.model.Feature;
import de.vill.model.Group;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.OrConstraint;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Describes with constraints that a group needs a minimum and a maximum number
 * of features, for example <code>[1..2]</code>.
 */
class GroupCardinality {

    private static final Logger LOGGER = LogManager.getLogger();

    /** The bound of a large group can need very many constraints. */
    private static final int MAX_CONSTRAINTS = 4000;

    private final String parent;
    private final List<String> members;
    private final int lower;
    private final int upper;

    /**
     * @param parent the feature above the group, or null if it is always selected
     * @param group  a group of any type
     */
    GroupCardinality(final String parent, final Group group) {
        this.parent = parent;
        members = group.getFeatures().stream().map(Feature::getFeatureName).toList();
        lower = lowerOf(group);
        upper = upperOf(group);
    }

    private int lowerOf(final Group group) {
        if (group.getFeatures().isEmpty()) {
            return 0;
        }
        return switch (group.GROUPTYPE) {
            case OPTIONAL -> 0;
            case MANDATORY -> group.getFeatures().size();
            case OR, ALTERNATIVE -> 1;
            case GROUP_CARDINALITY -> group.getCardinality().lower;
        };
    }

    private int upperOf(final Group group) {
        final int size = group.getFeatures().size();
        return switch (group.GROUPTYPE) {
            case ALTERNATIVE -> 1;
            case GROUP_CARDINALITY -> Math.min(group.getCardinality().upper, size);
            default -> size;
        };
    }

    /** Returns how many features the group needs at least. */
    int getLower() {
        return lower;
    }

    /** Returns how many features the group can have. */
    int getUpper() {
        return upper;
    }

    List<Constraint> toConstraints() {
        if (members.isEmpty()) {
            return List.of();
        }
        if (lower > members.size() || lower > upper) {
            // The group can never be valid, so the feature above it cannot be selected
            final Constraint above = TraVarTUtils.createLiteral(parent == null ? members.get(0) : parent);
            return parent == null ? List.of(above, new NotConstraint(above)) : List.of(new NotConstraint(above));
        }
        final List<Constraint> constraints = new ArrayList<>();
        // At least 2 of 3: one of every two features
        final int neededIn = members.size() - lower + 1;
        if (lower > 0 && isPossible(neededIn)) {
            subsets(members, neededIn).forEach(part -> constraints.add(needsOne(part)));
        }
        // At most 2 of 4: never three features together
        if (upper < members.size() && isPossible(upper + 1)) {
            subsets(members, upper + 1).forEach(part -> constraints.add(excludesEachOther(part)));
        }
        return constraints;
    }

    private Constraint needsOne(final List<String> part) {
        final Constraint one =
                part.size() == 1 ? TraVarTUtils.createLiteral(part.get(0)) : new OrConstraint(literals(part));
        return parent == null ? one : new ImplicationConstraint(TraVarTUtils.createLiteral(parent), one);
    }

    private Constraint excludesEachOther(final List<String> part) {
        return switch (part.size()) {
            case 1 -> new NotConstraint(TraVarTUtils.createLiteral(part.get(0)));
            case 2 ->
                new ImplicationConstraint(
                        TraVarTUtils.createLiteral(part.get(0)),
                        new NotConstraint(TraVarTUtils.createLiteral(part.get(1))));
            default -> new NotConstraint(new AndConstraint(literals(part)));
        };
    }

    private Constraint[] literals(final List<String> names) {
        return names.stream().map(TraVarTUtils::createLiteral).toArray(Constraint[]::new);
    }

    private boolean isPossible(final int selected) {
        long number = 1;
        for (int i = 1; i <= Math.min(selected, members.size() - selected) && number <= MAX_CONSTRAINTS; i++) {
            number = number * (members.size() - i + 1) / i;
        }
        if (selected <= 2) {
            // Not more than for a group of the type alternative
            return true;
        }
        if (number > MAX_CONSTRAINTS) {
            LOGGER.warn(
                    "The cardinality [{}..{}] of a group below {} needs too many constraints, some wrong configurations are possible",
                    lower,
                    upper,
                    parent);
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
                    .forEach(rest -> subsets.add(
                            Stream.concat(Stream.of(first), rest.stream()).toList()));
        }
        return subsets;
    }
}
