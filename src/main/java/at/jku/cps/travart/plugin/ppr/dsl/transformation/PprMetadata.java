/*******************************************************************************
 * This Source Code Form is subject to the terms of the Mozilla
 * Public License, v. 2.0. If a copy of the MPL was not distributed
 * with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 *
 * Contributors:
 *     @author Kevin Feichtinger
 *
 * Stores a PPR-DSL model in the attributes of a UVL model.
 *
 * Copyright 2026 Karlsruhe Institute of Technology (KIT)
 * KASTEL - Dependability of Software-intensive Systems
 * All rights reserved
 *******************************************************************************/
package at.jku.cps.travart.plugin.ppr.dsl.transformation;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import at.jku.cps.travart.core.exception.NotSupportedVariabilityTypeException;
import at.jku.cps.travart.core.helpers.TraVarTUtils;
import at.sqi.ppr.dsl.reader.constants.DslConstants;
import at.sqi.ppr.dsl.serializer.AttributeDslSerializer;
import at.sqi.ppr.dsl.serializer.ConstraintDslSerializer;
import at.sqi.ppr.dsl.serializer.DslSerializerException;
import at.sqi.ppr.dsl.serializer.ProcessDslSerializer;
import at.sqi.ppr.dsl.serializer.ProductDslSerializer;
import at.sqi.ppr.dsl.serializer.ResourceDslSerializer;
import at.sqi.ppr.model.AssemblySequence;
import at.sqi.ppr.model.NamedObject;
import at.sqi.ppr.model.constraint.Constraint;
import at.sqi.ppr.model.process.Process;
import at.sqi.ppr.model.product.Product;
import at.sqi.ppr.model.resource.Resource;
import de.vill.model.Attribute;
import de.vill.model.Feature;
import de.vill.model.FeatureModel;

/**
 * Every feature has an attribute with its element as it is written in the
 * PPR-DSL. The root has everything that is not a feature.
 */
class PprMetadata {

	static final String KEY = "pprDsl";

	private final FeatureModel model;

	PprMetadata(final FeatureModel model) {
		this.model = model;
	}

	void write(final AssemblySequence asq) throws NotSupportedVariabilityTypeException {
		try {
			final Map<String, Attribute<?>> others = new LinkedHashMap<>();
			for (final NamedObject attribute : asq.getDefinedAttributes().values()) {
				add(others, new AttributeDslSerializer().serializeAttribute(attribute));
			}
			// Only products can have the same name as another element, so they are the first
			for (final Product product : asq.getProducts().values()) {
				final String text = product.getName() == null ? undefined(DslConstants.PRODUCT_ENTITY, product.getId())
						: new ProductDslSerializer().serializeProduct(product);
				if (isPart(product.getId(), asq)) {
					write(product.getId(), text);
				} else {
					add(others, text);
				}
			}
			for (final Resource resource : asq.getResources().values()) {
				write(resource.getId(), resource.getName() == null
						? undefined(DslConstants.RESOURCE_ENTITY, resource.getId())
						: new ResourceDslSerializer().serializeResource(resource));
			}
			for (final Process process : asq.getProcesses().values()) {
				write(process.getId(), process.getName() == null
						? undefined(DslConstants.PROCESS_ENTITY, process.getId())
						: new ProcessDslSerializer().serializeProcess(process, asq));
			}
			for (final Constraint constraint : asq.getGlobalConstraints()) {
				add(others, new ConstraintDslSerializer().serializeConstraint(constraint));
			}
			TraVarTUtils.addAttribute(model.getRootFeature(), KEY, others);
		} catch (final DslSerializerException e) {
			throw new NotSupportedVariabilityTypeException(e);
		}
	}

	private boolean isPart(final String product, final AssemblySequence asq) {
		return model.getFeatureMap().containsKey(product) && !asq.getResources().containsKey(product)
				&& !asq.getProcesses().containsKey(product);
	}

	/** An element that is only used gets no properties, so the way back can see it. */
	private String undefined(final String kind, final String id) {
		return kind + " \"" + id + "\": {}";
	}

	private void write(final String feature, final String text) {
		TraVarTUtils.addAttribute(model.getFeatureMap().get(feature), KEY, escape(text));
	}

	/** Names each text after its kind and with a number, because UVL does not keep the order. */
	private void add(final Map<String, Attribute<?>> texts, final String text) {
		final String key = text.substring(0, text.indexOf(' ')).toLowerCase() + (texts.size() + 1);
		texts.put(key, new Attribute<>(key, escape(text), model.getRootFeature()));
	}

	/** UVL texts have one line and no single quotes. */
	private String escape(final String text) {
		return text.strip().replaceAll("\n\t*", " ").replace("&", "&amp;").replace("'", "&apos;");
	}

	private String unescape(final String text) {
		return text.replace("&apos;", "'").replace("&amp;", "&");
	}

	/** Returns whether the model was written in the PPR-DSL. */
	boolean exists() {
		return get(model.getRootFeature()) instanceof Map;
	}

	/** Returns the definitions of attributes, the complete products and the constraints. */
	List<String> readOthers() {
		return ((Map<?, ?>) get(model.getRootFeature())).entrySet().stream()
				.sorted(Comparator.comparing(entry -> number(entry.getKey().toString())))
				.map(entry -> unescape(((Attribute<?>) entry.getValue()).getValue().toString())).toList();
	}

	private int number(final String key) {
		return Integer.parseInt("0" + key.replaceAll("\\D", ""));
	}

	/** Returns the element of a feature. New features have none. */
	Optional<String> read(final Feature feature) {
		return Optional.ofNullable(get(feature)).filter(String.class::isInstance).map(String.class::cast)
				.map(this::unescape);
	}

	private Object get(final Feature feature) {
		return feature.getAttributes().containsKey(KEY) ? feature.getAttributes().get(KEY).getValue() : null;
	}
}
