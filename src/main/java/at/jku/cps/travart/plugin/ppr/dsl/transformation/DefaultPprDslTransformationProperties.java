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
 * The names of the attributes that the transformations use.
 *
 * Copyright 2023 Johannes Kepler University Linz
 * LIT Cyber-Physical Systems Lab
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

/** The names and default values that the transformations use for features and attributes. */
public final class DefaultPprDslTransformationProperties {

    /** The features above all products, processes and resources. */
    public static final String PRODUCT_ROOT = "product";

    public static final String PROCESS_ROOT = "process";
    public static final String RESOURCE_ROOT = "resource";

    public static final String VISIBILITY = "visibility";

    public static final String PARTIAL_PRODUCT_ATTRIBUTE = "partialProduct";
    public static final String PARTIAL_PRODUCT_DESCRIPTION = "Specifies if the given product is a partial one";
    public static final String PARTIAL_PRODUCT_DEFAULT_VALUE = "false";

    public static final String DELTA_FILE = "deltaFile";
    public static final String DELTA_FILE_TYPE = "Collection";
    public static final String DELTA_FILE_DESCRIPTION = "Specifies delta file(s) how the resource is build";
    public static final String DELTA_FILE_DEFAULT_VALUE = "";

    private DefaultPprDslTransformationProperties() {}
}
