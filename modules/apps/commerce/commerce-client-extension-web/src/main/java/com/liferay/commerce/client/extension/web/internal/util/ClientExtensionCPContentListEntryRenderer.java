/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.util;

import com.liferay.client.extension.type.CommerceProductTypeCET;
import com.liferay.commerce.client.extension.web.internal.type.deployer.Registrable;
import com.liferay.commerce.product.constants.CPPortletKeys;
import com.liferay.commerce.product.content.render.list.entry.CPContentListEntryRenderer;
import com.liferay.portal.kernel.util.HashMapDictionaryBuilder;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.Dictionary;
import java.util.Locale;

/**
 * Lists the products of a client extension product type in the product
 * publisher, search results and comparison widgets, which otherwise render
 * nothing for a product type they do not know.
 *
 * @author Fabian Bouché
 */
public class ClientExtensionCPContentListEntryRenderer
	implements CPContentListEntryRenderer, Registrable {

	public ClientExtensionCPContentListEntryRenderer(
		CommerceProductTypeCET commerceProductTypeCET,
		CPContentListEntryRenderer defaultCPContentListEntryRenderer) {

		_commerceProductTypeCET = commerceProductTypeCET;
		_defaultCPContentListEntryRenderer = defaultCPContentListEntryRenderer;
	}

	@Override
	public Dictionary<String, Object> getDictionary() {
		return HashMapDictionaryBuilder.<String, Object>put(
			"commerce.product.content.list.entry.renderer.key", getKey()
		).put(
			"commerce.product.content.list.entry.renderer.order", 10
		).put(
			"commerce.product.content.list.entry.renderer.portlet.name",
			new String[] {
				CPPortletKeys.CP_COMPARE_CONTENT_WEB,
				CPPortletKeys.CP_PUBLISHER_WEB, CPPortletKeys.CP_SEARCH_RESULTS
			}
		).put(
			"commerce.product.content.list.entry.renderer.type",
			_commerceProductTypeCET.getProductTypeName()
		).build();
	}

	@Override
	public String getKey() {
		return "list-entry-" +
			_commerceProductTypeCET.getExternalReferenceCode();
	}

	@Override
	public String getLabel(Locale locale) {
		return _commerceProductTypeCET.getName(locale);
	}

	@Override
	public void render(
			HttpServletRequest httpServletRequest,
			HttpServletResponse httpServletResponse)
		throws Exception {

		_defaultCPContentListEntryRenderer.render(
			httpServletRequest, httpServletResponse);
	}

	private final CommerceProductTypeCET _commerceProductTypeCET;
	private final CPContentListEntryRenderer _defaultCPContentListEntryRenderer;

}