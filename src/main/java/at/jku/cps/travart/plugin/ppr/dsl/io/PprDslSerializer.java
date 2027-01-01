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
 * Writes PPR-DSL files with the PPR-DSL library.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.io;

import at.jku.cps.travart.core.common.Format;
import at.jku.cps.travart.core.common.ISerializer;
import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.sqi.ppr.dsl.serializer.AssemblySequenceDslSerializer;
import at.sqi.ppr.dsl.serializer.AttributeDslSerializer;
import at.sqi.ppr.dsl.serializer.ConstraintDslSerializer;
import at.sqi.ppr.dsl.serializer.DslSerializerException;
import at.sqi.ppr.dsl.serializer.ProcessDslSerializer;
import at.sqi.ppr.dsl.serializer.ProductDslSerializer;
import at.sqi.ppr.dsl.serializer.ResourceDslSerializer;
import at.sqi.ppr.model.AssemblySequence;

/** Writes PPR-DSL files. */
public class PprDslSerializer implements ISerializer<AssemblySequence> {

    @Override
    public String serialize(final AssemblySequence model) throws NotSupportedVariabilityTypeException {
        final AssemblySequenceDslSerializer serializer = new AssemblySequenceDslSerializer(
                new AttributeDslSerializer(),
                new ProductDslSerializer(),
                new ResourceDslSerializer(),
                new ProcessDslSerializer(),
                new ConstraintDslSerializer());
        try {
            return serializer.serializeAssemblySequence(model);
        } catch (final DslSerializerException e) {
            throw new NotSupportedVariabilityTypeException(e);
        }
    }

    @Override
    public Format getFormat() {
        return PprDslFormat.DSL_FORMAT;
    }
}
