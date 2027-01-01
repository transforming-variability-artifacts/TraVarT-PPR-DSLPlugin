/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * A group of a UVL model as it is stored in the metadata.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import de.vill.model.Cardinality;
import de.vill.model.Group;
import de.vill.model.Group.GroupType;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * For example <code>2.1 or Car</code> for the first feature of the second group
 * below the feature Car. The order is stored, because the library changes it.
 *
 * @param text the numbers, the type and the feature above the group
 */
record UvlGroup(String text) {

    private static final Pattern FORMAT = Pattern.compile(
            "(?<number>\\d{1,9})\\.(?<position>\\d{1,9}) (?<type>\\w+|\\[(?<lower>\\d{1,9})\\.\\.(?<upper>\\d{1,10})]) (?<parent>.+)");

    /** Returns whether the text can be read. Somebody can have changed it. */
    boolean isValid() {
        final Matcher matcher = FORMAT.matcher(text);
        if (!matcher.matches()) {
            return false;
        }
        return matcher.group("lower") == null
                ? findType(matcher.group("type")).isPresent()
                : Long.parseLong(matcher.group("lower")) <= Long.parseLong(matcher.group("upper"));
    }

    int number() {
        return Integer.parseInt(read("number"));
    }

    int position() {
        return Integer.parseInt(read("position"));
    }

    String parent() {
        return read("parent");
    }

    /** Creates the group without features. */
    Group create() {
        if (read("lower") == null) {
            return new Group(findType(read("type")).orElseThrow());
        }
        final Group group = new Group(GroupType.GROUP_CARDINALITY);
        group.setCardinality(new Cardinality(
                Integer.parseInt(read("lower")), (int) Math.min(Integer.MAX_VALUE, Long.parseLong(read("upper")))));
        return group;
    }

    private Optional<GroupType> findType(final String type) {
        return Arrays.stream(GroupType.values())
                .filter(value -> value != GroupType.GROUP_CARDINALITY)
                .filter(value -> value.name().equalsIgnoreCase(type))
                .findFirst();
    }

    private String read(final String part) {
        final Matcher matcher = FORMAT.matcher(text);
        if (!matcher.matches()) {
            throw new IllegalStateException("Not a group: " + text);
        }
        return matcher.group(part);
    }
}
