/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.product.content.web.internal.helper;

import com.liferay.commerce.product.catalog.CPCatalogEntry;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.WebKeys;
import com.liferay.portal.vulcan.extension.ExtensionProvider;
import com.liferay.portal.vulcan.extension.ExtensionProviderRegistry;
import com.liferay.portal.vulcan.fields.NestedFieldsContext;
import com.liferay.portal.vulcan.fields.NestedFieldsContextThreadLocal;

import jakarta.servlet.http.HttpServletRequest;

import java.io.Serializable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Gives templates the values that extend a product: the fields added to the
 * Product object and the entries of the objects related to it.
 *
 * <p>
 * Only what the storefront APIs show is given: the fields whose
 * <code>storefrontVisibility</code> is set, with their <code>_i18n</code>
 * variant when they are localized, and the relationships whose field in the
 * related object has it, as lists of maps (a map for a one to one
 * relationship). Values are read once per product and request.
 * </p>
 *
 * @author Fabian Bouché
 */
public class CPExtensionHelper {

	public CPExtensionHelper(
		ExtensionProviderRegistry extensionProviderRegistry,
		HttpServletRequest httpServletRequest) {

		_extensionProviderRegistry = extensionProviderRegistry;
		_httpServletRequest = httpServletRequest;
	}

	/**
	 * Returns the values that extend the product of the catalog entry, by
	 * field or relationship name, or an empty map if there are none.
	 */
	public Map<String, Object> getValues(CPCatalogEntry cpCatalogEntry) {
		if (cpCatalogEntry == null) {
			return Collections.emptyMap();
		}

		Map<Long, Map<String, Object>> valuesMap = _getValuesMap();

		return valuesMap.computeIfAbsent(
			cpCatalogEntry.getCProductId(), this::_getValues);
	}

	private Map<String, Object> _getValues(long cProductId) {
		ThemeDisplay themeDisplay =
			(ThemeDisplay)_httpServletRequest.getAttribute(
				WebKeys.THEME_DISPLAY);

		if (themeDisplay == null) {
			return Collections.emptyMap();
		}

		List<ExtensionProvider> extensionProviders =
			_extensionProviderRegistry.getExtensionProviders(
				themeDisplay.getCompanyId(), _CLASS_NAME);

		if (extensionProviders.isEmpty()) {
			return Collections.emptyMap();
		}

		Map<String, Object> values = new HashMap<>();

		try {
			Set<String> names = new LinkedHashSet<>();

			for (ExtensionProvider extensionProvider : extensionProviders) {
				names.addAll(
					extensionProvider.getExtendedPropertyDefinitions(
						themeDisplay.getCompanyId(), _CLASS_NAME
					).keySet());
			}

			// Relationships are only read when they are asked for as nested
			// fields

			NestedFieldsContext nestedFieldsContext =
				NestedFieldsContextThreadLocal.getNestedFieldsContext();

			NestedFieldsContextThreadLocal.setNestedFieldsContext(
				new NestedFieldsContext(1, new ArrayList<>(names)));

			try {
				Map<String, Object> entity = HashMapBuilder.<String, Object>put(
					"productId", cProductId
				).build();

				for (ExtensionProvider extensionProvider : extensionProviders) {
					Map<String, Serializable> extendedProperties =
						extensionProvider.getExtendedProperties(
							themeDisplay.getCompanyId(),
							themeDisplay.getUserId(), _CLASS_NAME, entity);

					if (extendedProperties == null) {
						continue;
					}

					values.putAll(extendedProperties);
				}
			}
			finally {
				NestedFieldsContextThreadLocal.setNestedFieldsContext(
					nestedFieldsContext);
			}
		}
		catch (Exception exception) {
			_log.error(
				"Unable to get the extension of product " + cProductId,
				exception);
		}

		return values;
	}

	private Map<Long, Map<String, Object>> _getValuesMap() {
		Map<Long, Map<String, Object>> valuesMap =
			(Map<Long, Map<String, Object>>)_httpServletRequest.getAttribute(
				CPExtensionHelper.class.getName());

		if (valuesMap == null) {
			valuesMap = new HashMap<>();

			_httpServletRequest.setAttribute(
				CPExtensionHelper.class.getName(), valuesMap);
		}

		return valuesMap;
	}

	/**
	 * The storefront DTO of a product, whose extension the storefront APIs
	 * filter
	 */
	private static final String _CLASS_NAME =
		"com.liferay.headless.commerce.delivery.catalog.dto.v1_0.Product";

	private static final Log _log = LogFactoryUtil.getLog(
		CPExtensionHelper.class);

	private final ExtensionProviderRegistry _extensionProviderRegistry;
	private final HttpServletRequest _httpServletRequest;

}