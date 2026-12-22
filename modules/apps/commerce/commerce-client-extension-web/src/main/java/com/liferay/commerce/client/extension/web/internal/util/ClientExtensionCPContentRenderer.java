/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.util;

import com.liferay.account.model.AccountEntry;
import com.liferay.client.extension.type.CommerceProductRendererCET;
import com.liferay.commerce.client.extension.web.internal.type.deployer.Registrable;
import com.liferay.commerce.constants.CommerceWebKeys;
import com.liferay.commerce.context.CommerceContext;
import com.liferay.commerce.currency.model.CommerceCurrency;
import com.liferay.commerce.product.catalog.CPCatalogEntry;
import com.liferay.commerce.product.catalog.CPSku;
import com.liferay.commerce.product.content.render.CPContentRenderer;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.HashMapDictionaryBuilder;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.Dictionary;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * @author Fabian Bouché
 */
public class ClientExtensionCPContentRenderer
	implements CPContentRenderer, Registrable {

	public ClientExtensionCPContentRenderer(
		CommerceProductRendererCET commerceProductRendererCET,
		CPContentRenderer defaultCPContentRenderer) {

		_commerceProductRendererCET = commerceProductRendererCET;
		_defaultCPContentRenderer = defaultCPContentRenderer;
	}

	@Override
	public Dictionary<String, Object> getDictionary() {
		return HashMapDictionaryBuilder.<String, Object>put(
			"commerce.product.content.renderer.key", getKey()
		).put(
			"commerce.product.content.renderer.order", 1
		).put(
			"commerce.product.content.renderer.type",
			_commerceProductRendererCET.getProductTypeName()
		).build();
	}

	@Override
	public String getKey() {
		return _commerceProductRendererCET.getExternalReferenceCode();
	}

	@Override
	public String getLabel(Locale locale) {
		return _commerceProductRendererCET.getName(locale);
	}

	@Override
	public void render(
			CPCatalogEntry cpCatalogEntry,
			HttpServletRequest httpServletRequest,
			HttpServletResponse httpServletResponse)
		throws Exception {

		if (_commerceProductRendererCET.isIncludeDefaultRenderer()) {
			_defaultCPContentRenderer.render(
				cpCatalogEntry, httpServletRequest, httpServletResponse);
		}

		Map<String, String> attributes = HashMapBuilder.put(
			"cp-definition-id",
			String.valueOf(cpCatalogEntry.getCPDefinitionId())
		).put(
			"product-id", String.valueOf(cpCatalogEntry.getCProductId())
		).put(
			"product-name", cpCatalogEntry.getName()
		).build();

		List<CPSku> cpSkus = cpCatalogEntry.getCPSkus();

		if (!cpSkus.isEmpty()) {
			CPSku cpSku = cpSkus.get(0);

			attributes.put("sku-id", String.valueOf(cpSku.getCPInstanceId()));
		}

		CommerceContext commerceContext =
			(CommerceContext)httpServletRequest.getAttribute(
				CommerceWebKeys.COMMERCE_CONTEXT);

		if (commerceContext != null) {
			AccountEntry accountEntry = commerceContext.getAccountEntry();

			if (accountEntry != null) {
				attributes.put(
					"account-id",
					String.valueOf(accountEntry.getAccountEntryId()));
			}

			attributes.put(
				"channel-id",
				String.valueOf(commerceContext.getCommerceChannelId()));

			CommerceCurrency commerceCurrency =
				commerceContext.getCommerceCurrency();

			if (commerceCurrency != null) {
				attributes.put("currency-code", commerceCurrency.getCode());
			}
		}

		CustomElementUtil.render(
			attributes, _commerceProductRendererCET.getCSSURLs(),
			_commerceProductRendererCET.getHTMLElementName(),
			httpServletResponse, _commerceProductRendererCET.getURLs(),
			_commerceProductRendererCET.isUseESM());
	}

	private final CommerceProductRendererCET _commerceProductRendererCET;
	private final CPContentRenderer _defaultCPContentRenderer;

}