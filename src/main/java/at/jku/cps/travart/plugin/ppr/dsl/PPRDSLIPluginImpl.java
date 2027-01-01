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
 * The PPR-DSL plugin: brings together everything that TraVarT needs for PPR-DSL models.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl;

import at.jku.cps.travart.core.common.IDeserializer;
import at.jku.cps.travart.core.common.IModelTransformer;
import at.jku.cps.travart.core.common.IPlugin;
import at.jku.cps.travart.core.common.ISerializer;
import at.jku.cps.travart.core.common.IStatistics;
import at.jku.cps.travart.plugin.ppr.dsl.io.PprDslDeserializer;
import at.jku.cps.travart.plugin.ppr.dsl.io.PprDslFormat;
import at.jku.cps.travart.plugin.ppr.dsl.io.PprDslSerializer;
import at.jku.cps.travart.plugin.ppr.dsl.transformation.PprModelTransformerImpl;
import at.sqi.ppr.model.AssemblySequence;
import java.util.List;
import org.pf4j.Extension;

/** Gives TraVarT access to the transformations, the reader, the writer and the statistics for the PPR-DSL. */
@Extension
public class PPRDSLIPluginImpl implements IPlugin<AssemblySequence> {

    public static final String ID = "ppr-dsl-plugin";

    @Override
    public IModelTransformer<AssemblySequence> getTransformer() {
        return new PprModelTransformerImpl();
    }

    @Override
    public IDeserializer<AssemblySequence> getDeserializer() {
        return new PprDslDeserializer();
    }

    @Override
    public ISerializer<AssemblySequence> getSerializer() {
        return new PprDslSerializer();
    }

    @Override
    public String getName() {
        return PprDslFormat.LANGUAGE_NAME;
    }

    @Override
    public String getAbbreviation() {
        return PprDslFormat.LANGUAGE_NAME;
    }

    @Override
    public String getVersion() {
        return "0.1.0-SNAPSHOT";
    }

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public List<String> getSupportedFileExtensions() {
        return List.of(PprDslFormat.FILE_EXTENSION);
    }

    @Override
    public IStatistics<AssemblySequence> getStatistics() {
        return new PprDslStatistics();
    }
}
