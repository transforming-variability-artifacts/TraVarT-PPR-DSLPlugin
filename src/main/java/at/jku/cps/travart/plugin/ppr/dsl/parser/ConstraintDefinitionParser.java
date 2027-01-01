/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *     @author Prankur Agarwal
 *
 * Reads the constraints of a PPR-DSL model and creates UVL constraints.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.parser;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.jku.cps.travart.plugin.ppr.dsl.exception.ParserException;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.product.Product;
import de.vill.model.FeatureModel;
import de.vill.model.constraint.AndConstraint;
import de.vill.model.constraint.Constraint;
import de.vill.model.constraint.ImplicationConstraint;
import de.vill.model.constraint.NotConstraint;
import de.vill.model.constraint.OrConstraint;
import de.vill.model.constraint.ParenthesisConstraint;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Reads definitions such as <code>A, B, C -> A implies (B or not C)</code>. The
 * names before the arrow are only a list of the elements that are used.
 */
public class ConstraintDefinitionParser {

    public static final String DELIMITER = ",";
    public static final String DEFINITION_ARROW = "->";
    public static final String IMPLIES = "implies";
    public static final String OR = "or";
    public static final String AND = "and";
    public static final String NOT = "not";
    public static final String OPEN_PARENTHESIS = "(";
    public static final String CLOSE_PARENTHESIS = ")";

    private static final String END = "";
    private static final String SYMBOL = "[()]|[^\\s()]+";

    private final FeatureModel fm;
    private final AssemblySequence asq;
    private List<String> symbols;
    private int index;

    public ConstraintDefinitionParser(final FeatureModel fm, final AssemblySequence asq) {
        this.fm = Objects.requireNonNull(fm);
        this.asq = Objects.requireNonNull(asq);
    }

    /**
     * Reads one definition.
     *
     * @throws ParserException if the definition is not complete, or uses something
     *                         that is neither a feature nor a complete product
     */
    public Constraint parse(final String definition) throws ParserException {
        final String formula = definition.substring(
                definition.contains(DEFINITION_ARROW)
                        ? definition.indexOf(DEFINITION_ARROW) + DEFINITION_ARROW.length()
                        : 0);
        symbols = createPattern()
                .matcher(formula)
                .results()
                .map(MatchResult::group)
                .toList();
        index = 0;
        final Constraint constraint = implies();
        if (!END.equals(symbol())) {
            throw new ParserException("\"" + symbol() + "\" is not expected");
        }
        return constraint;
    }

    /** A name can contain spaces and parentheses. Then it is one symbol, not several. */
    private Pattern createPattern() {
        final String names = Stream.concat(fm.getFeatureMap().keySet().stream(), asq.getProducts().keySet().stream())
                .distinct()
                .filter(name -> !name.matches(SYMBOL))
                .sorted(Comparator.comparing(String::length).reversed())
                .map(name -> Pattern.quote(name) + "(?=[\\s()]|$)|")
                .collect(Collectors.joining());
        return Pattern.compile(names + SYMBOL);
    }

    private Constraint implies() {
        Constraint left = or();
        while (accept(IMPLIES)) {
            left = new ImplicationConstraint(left, or());
        }
        return left;
    }

    private Constraint or() {
        Constraint left = and();
        while (accept(OR)) {
            left = new OrConstraint(left, and());
        }
        return left;
    }

    private Constraint and() {
        Constraint left = not();
        while (accept(AND)) {
            left = new AndConstraint(left, not());
        }
        return left;
    }

    private Constraint not() {
        if (accept(NOT)) {
            return new NotConstraint(not());
        }
        if (accept(OPEN_PARENTHESIS)) {
            final Constraint inner = implies();
            if (!accept(CLOSE_PARENTHESIS)) {
                throw new ParserException("A closing parenthesis is missing");
            }
            return new ParenthesisConstraint(inner);
        }
        return element();
    }

    private Constraint element() {
        final String name = symbol();
        if (END.equals(name)) {
            throw new ParserException("The end is missing");
        }
        index++;
        if (fm.getFeatureMap().containsKey(name)) {
            return TraVarTUtils.createLiteral(name);
        }
        final Product product = asq.getProducts().get(name);
        if (product == null) {
            throw new ParserException("\"" + name + "\" is not known");
        }
        return partsOf(product);
    }

    /** A complete product is not a feature. It is there if all of its parts are. */
    private Constraint partsOf(final Product product) {
        final Constraint parts = product.getRequires().stream()
                .<Constraint>map(part -> fm.getFeatureMap().containsKey(part.getId())
                        ? TraVarTUtils.createLiteral(part.getId())
                        : partsOf(part))
                .reduce(AndConstraint::new)
                .orElseThrow(() -> new ParserException("The product \"" + product.getId() + "\" has no parts"));
        return parts instanceof AndConstraint ? new ParenthesisConstraint(parts) : parts;
    }

    private String symbol() {
        return index < symbols.size() ? symbols.get(index) : END;
    }

    private boolean accept(final String expected) {
        if (expected.equals(symbol())) {
            index++;
            return true;
        }
        return false;
    }
}
