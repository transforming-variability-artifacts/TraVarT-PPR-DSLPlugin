/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Transforms the processes of a PPR-DSL model to UVL.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.process.Process;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import java.util.ArrayList;
import java.util.List;

/**
 * A process also requires its input products and its resources. Its visibility
 * says which products and processes have to be selected before.
 */
class ProcessTransformer extends ElementTransformer {

    private static final String AND = " &&  ";

    private final AssemblySequence assemblySequence;

    ProcessTransformer(final FeatureModel model, final String rootName, final AssemblySequence assemblySequence) {
        super(
                model,
                rootName,
                assemblySequence.getProcesses().values().stream()
                        .map(PprElement::new)
                        .toList());
        this.assemblySequence = assemblySequence;
    }

    @Override
    protected void addAttributes(final Feature feature, final PprElement element) {
        if (element.isAbstract()) {
            TraVarTUtils.addAttribute(feature, DefaultPprDslTransformationProperties.VISIBILITY, false);
        } else {
            TraVarTUtils.addAttribute(feature, DefaultPprDslTransformationProperties.VISIBILITY, visibilityOf(element));
        }
    }

    private String visibilityOf(final PprElement element) {
        final List<String> conditions = new ArrayList<>();
        assemblySequence
                .getInputRelationsOfProcess(getProcess(element))
                .forEach(input -> conditions.add(isSelected(input.getProduct().getId())));
        if (conditions.isEmpty()) {
            conditions.add(String.valueOf(false));
        }
        element.required().forEach(required -> conditions.add(isSelected(required)));
        return String.join(AND, conditions);
    }

    private String isSelected(final String name) {
        return "isSelected(" + name + ")";
    }

    @Override
    protected void addRequirements(final PprElement element) {
        assemblySequence
                .getInputRelationsOfProcess(getProcess(element))
                .forEach(input -> addRequires(element.id(), input.getProduct().getId()));
        getProcess(element)
                .getResourceProcessRelations()
                .values()
                .forEach(relation ->
                        addRequires(element.id(), relation.getResource().getId()));
    }

    private Process getProcess(final PprElement element) {
        return assemblySequence.getProcesses().get(element.id());
    }
}
