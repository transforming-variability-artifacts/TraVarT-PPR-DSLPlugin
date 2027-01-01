/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * The common operations on products, processes and resources.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.sqi.ppr.model.NamedObject;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * All products, all processes or all resources of a model. The PPR-DSL library
 * has no common type for them. {@link PprElement} only reads an element, this
 * class also changes its relations.
 *
 * @param <T>         the type of the elements in the library
 * @param name        the name of the kind in a PPR-DSL file
 * @param elements    the elements by their unique names
 * @param definitions the attributes that all elements of this kind have
 * @param constructor creates an element from its unique name and its name
 * @param description creates the common view on an element
 * @param relations   the relations to other elements
 * @param abstraction sets whether an element is abstract
 */
record PprKind<T>(
        String name,
        Map<String, T> elements,
        Map<String, NamedObject> definitions,
        BiFunction<String, String, T> constructor,
        Function<T, PprElement> description,
        Relations<T> relations,
        BiConsumer<T, Boolean> abstraction) {

    /** Returns the list of an element for each kind of relation. */
    record Relations<T>(
            Function<T, List<T>> implemented,
            Function<T, List<T>> required,
            Function<T, List<T>> excluded,
            Function<T, List<T>> children) {}

    boolean contains(final String id) {
        return elements.containsKey(id);
    }

    /** Without a name, the element is only used, but not defined. */
    void create(final String id, final String elementName) {
        elements.put(id, constructor.apply(id, elementName));
    }

    PprElement describe(final String id) {
        return description.apply(elements.get(id));
    }

    Collection<String> children(final String id) {
        return relations.children().apply(elements.get(id)).stream()
                .map(description)
                .map(PprElement::id)
                .toList();
    }

    void setAbstract(final String id, final boolean isAbstract) {
        abstraction.accept(elements.get(id), isAbstract);
    }

    void addImplemented(final String id, final String other) {
        add(relations.implemented(), id, other);
    }

    void addRequired(final String id, final String other) {
        add(relations.required(), id, other);
    }

    void addExcluded(final String id, final String other) {
        add(relations.excluded(), id, other);
    }

    void addChild(final String id, final String other) {
        add(relations.children(), id, other);
    }

    private void add(final Function<T, List<T>> relation, final String id, final String other) {
        final List<T> others = relation.apply(elements.get(id));
        if (!others.contains(elements.get(other))) {
            others.add(elements.get(other));
        }
    }

    /** Removes what an element implements or requires, except for the ones to keep. */
    void keepRequirements(final String id, final Predicate<String> isKept) {
        keep(relations.implemented(), id, isKept);
        keep(relations.required(), id, isKept);
    }

    void keepExcluded(final String id, final Predicate<String> isKept) {
        keep(relations.excluded(), id, isKept);
    }

    void keepChildren(final String id, final Predicate<String> isKept) {
        keep(relations.children(), id, isKept);
    }

    private void keep(final Function<T, List<T>> relation, final String id, final Predicate<String> isKept) {
        relation.apply(elements.get(id))
                .removeIf(other -> !isKept.test(description.apply(other).id()));
    }
}
