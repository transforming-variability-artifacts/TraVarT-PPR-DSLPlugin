/*******************************************************************************
 * The file format of the PPR-DSL
 *
 * @author Kevin Feichtinger
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.io;

import at.jku.cps.travart.core.common.Format;

public final class PprDslFormat {

	public static final String LANGUAGE_NAME = "PPR-DSL";
	public static final String FILE_EXTENSION = ".dsl";
	public static final Format DSL_FORMAT = new Format("dsl", FILE_EXTENSION, true, true);

	private PprDslFormat() {
	}
}
