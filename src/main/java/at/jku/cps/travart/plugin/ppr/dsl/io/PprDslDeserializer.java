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
 * Reads PPR-DSL files with the PPR-DSL library.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.io;

import at.jku.cps.travart.core.common.Format;
import at.jku.cps.travart.core.common.IDeserializer;
import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.sqi.ppr.dsl.reader.DslReader;
import at.sqi.ppr.dsl.reader.exceptions.DslParsingException;
import at.sqi.ppr.model.AssemblySequence;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Reads PPR-DSL files. */
public class PprDslDeserializer implements IDeserializer<AssemblySequence> {

    @Override
    public AssemblySequence deserializeFromFile(final Path path)
            throws IOException, NotSupportedVariabilityTypeException {
        // The library reports a missing file like an error in the model
        if (!Files.isReadable(path)) {
            throw new IOException("Cannot read the file " + path);
        }
        final AssemblySequence model;
        try {
            model = new DslReader().readDsl(path.toString());
        } catch (final DslParsingException | ClassCastException e) {
            // The library throws a ClassCastException for a value of the wrong type
            throw new NotSupportedVariabilityTypeException(e);
        }
        // The library only logs some errors and returns null
        if (model == null) {
            throw new NotSupportedVariabilityTypeException("The PPR-DSL library cannot read " + path + ", see the log");
        }
        return model;
    }

    @Override
    public AssemblySequence deserialize(final String serial, final Format format)
            throws NotSupportedVariabilityTypeException {
        // The library can only read files
        try {
            final Path file = Files.createTempFile("travart", PprDslFormat.FILE_EXTENSION);
            try {
                Files.writeString(file, serial);
                return deserializeFromFile(file);
            } finally {
                Files.delete(file);
            }
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Iterable<Format> supportedFormats() {
        return List.of(PprDslFormat.DSL_FORMAT);
    }
}
