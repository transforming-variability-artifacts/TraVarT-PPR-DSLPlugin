/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Transforms the products of a PPR-DSL model to UVL.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.product.Product;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;
import de.vill.model.Group.GroupType;
import java.util.List;

/**
 * Only the parts become features. The other products are the complete products
 * that can be built from them.
 */
class ProductTransformer extends ElementTransformer {

    private final ProductParts parts;

    ProductTransformer(final FeatureModel model, final String rootName, final AssemblySequence assemblySequence) {
        this(model, rootName, new ProductParts(assemblySequence));
    }

    private ProductTransformer(final FeatureModel model, final String rootName, final ProductParts parts) {
        super(model, rootName, parts.getParts().stream().map(PprElement::new).toList());
        this.parts = parts;
    }

    /**
     * A feature can only have one parent, so a child of several parts stays below
     * the root.
     */
    @Override
    protected void refineTree() {
        for (final Product part : parts.getParts()) {
            final List<Product> parents = parts.getParents(part);
            if (part.getImplementedProducts().isEmpty()
                    && parents.size() == 1
                    && !isAbove(
                            getFeature(part.getId()), getFeature(parents.get(0).getId()))) {
                TraVarTUtils.setGroup(
                        model,
                        getFeature(part.getId()),
                        getFeature(parents.get(0).getId()),
                        GroupType.OPTIONAL);
            }
        }
        parts.getCommonParts().forEach(part -> makePathMandatory(getFeature(part.getId())));
    }

    private boolean isAbove(final Feature feature, final Feature other) {
        return feature.equals(other)
                || TraVarTUtils.hasParentFeature(other) && isAbove(feature, TraVarTUtils.getParentFeature(other));
    }

    private void makePathMandatory(final Feature feature) {
        if (TraVarTUtils.isRoot(feature) || !TraVarTUtils.hasParentFeature(feature)) {
            return;
        }
        if (!TraVarTUtils.isInGroup(feature, GroupType.MANDATORY)) {
            TraVarTUtils.setGroup(model, feature, feature.getParentFeature(), GroupType.MANDATORY);
        }
        makePathMandatory(feature.getParentFeature());
    }
}
