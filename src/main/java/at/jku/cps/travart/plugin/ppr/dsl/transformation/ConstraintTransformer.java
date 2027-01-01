/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Transforms UVL constraints to PPR-DSL.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.jku.cps.travart.core.helpers.UVLTexts;
import at.jku.cps.travart.plugin.ppr.dsl.parser.ConstraintDefinitionWriter;
import at.sqi.ppr.model.AssemblySequence;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.LiteralConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.ParenthesisConstraint;
import java.util.Collection;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Two elements of the same kind have an attribute for simple constraints. All
 * others become constraints of the model.
 */
class ConstraintTransformer {

    private static final Logger LOGGER = LogManager.getLogger();

    private record Relation(PprKind<?> kind, String name, String other, boolean isExcludes) {}

    private final AssemblySequence asq;
    private final PprKinds kinds;
    private final ConstraintDefinitionWriter writer;

    /** @param features the elements that a constraint can use */
    ConstraintTransformer(final AssemblySequence asq, final Set<String> features) {
        this.asq = asq;
        kinds = new PprKinds(asq);
        writer = new ConstraintDefinitionWriter(features);
    }

    void add(final Constraint constraint) {
        if (addRequiresOrExcludes(constraint)) {
            return;
        }
        final Optional<String> definition = writer.write(constraint);
        if (definition.isEmpty()) {
            LOGGER.warn(
                    "The PPR-DSL cannot express {}, the constraint is left out and some wrong configurations are possible",
                    UVLTexts.writeConstraint(constraint));
            return;
        }
        asq.getGlobalConstraints().add(new at.sqi.ppr.model.constraint.Constraint(newId(), definition.get()));
    }

    /** Returns whether the PPR-DSL has something for this constraint. */
    boolean isPossible(final Constraint constraint) {
        return findRelation(constraint).isPresent() || writer.write(constraint).isPresent();
    }

    private String newId() {
        final Collection<String> used = new HashSet<>();
        asq.getGlobalConstraints().forEach(constraint -> used.add(constraint.getId()));
        int number = used.size() + 1;
        while (used.contains("C" + number)) {
            number++;
        }
        return "C" + number;
    }

    /** <code>A => B</code> and <code>A => !B</code> are attributes of the element A. */
    private boolean addRequiresOrExcludes(final Constraint constraint) {
        final Optional<Relation> relation = findRelation(constraint);
        relation.ifPresent(found -> {
            if (found.isExcludes()) {
                found.kind().addExcluded(found.name(), found.other());
            } else {
                found.kind().addRequired(found.name(), found.other());
            }
        });
        return relation.isPresent();
    }

    private Optional<Relation> findRelation(final Constraint constraint) {
        if (!(withoutParentheses(constraint) instanceof ImplicationConstraint implication)) {
            return Optional.empty();
        }
        final Optional<String> left = findName(implication.getLeft());
        final Constraint right = withoutParentheses(implication.getRight());
        final boolean isExcludes = right instanceof NotConstraint;
        final Optional<String> other = findName(right instanceof NotConstraint not ? not.getContent() : right);
        if (left.isEmpty() || other.isEmpty() || left.equals(other)) {
            return Optional.empty();
        }
        return kinds.findKind(left.get())
                .filter(elements -> elements.contains(other.get()))
                .map(elements -> new Relation(elements, left.get(), other.get(), isExcludes));
    }

    private Constraint withoutParentheses(final Constraint constraint) {
        return constraint instanceof ParenthesisConstraint parenthesis
                ? withoutParentheses(parenthesis.getContent())
                : constraint;
    }

    private Optional<String> findName(final Constraint constraint) {
        return withoutParentheses(constraint) instanceof LiteralConstraint literal
                ? Optional.of(TraVarTUtils.getLiteralName(literal))
                : Optional.empty();
    }
}
