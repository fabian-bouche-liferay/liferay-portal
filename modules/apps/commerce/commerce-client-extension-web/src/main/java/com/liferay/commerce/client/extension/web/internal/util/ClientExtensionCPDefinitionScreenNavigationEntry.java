/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.util;

import com.liferay.client.extension.type.CommerceProductTypeCET;
import com.liferay.commerce.client.extension.web.internal.type.deployer.Registrable;
import com.liferay.commerce.product.model.CPDefinition;
import com.liferay.commerce.product.service.CPDefinitionLocalService;
import com.liferay.commerce.product.servlet.taglib.ui.constants.CPDefinitionScreenNavigationConstants;
import com.liferay.frontend.taglib.servlet.taglib.ScreenNavigationEntry;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.HashMapDictionaryBuilder;
import com.liferay.portal.kernel.util.ParamUtil;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

import java.util.Dictionary;
import java.util.Locale;
import java.util.Objects;

/**
 * @author Fabian Bouché
 */
public class ClientExtensionCPDefinitionScreenNavigationEntry
	implements Registrable, ScreenNavigationEntry<CPDefinition> {

	public ClientExtensionCPDefinitionScreenNavigationEntry(
		CommerceProductTypeCET commerceProductTypeCET,
		CPDefinitionLocalService cpDefinitionLocalService) {

		_commerceProductTypeCET = commerceProductTypeCET;
		_cpDefinitionLocalService = cpDefinitionLocalService;
	}

	@Override
	public String getCategoryKey() {
		return _commerceProductTypeCET.getProductTypeName();
	}

	@Override
	public Dictionary<String, Object> getDictionary() {
		return HashMapDictionaryBuilder.<String, Object>put(
			"screen.navigation.category.order", 50
		).put(
			"screen.navigation.entry.order", 50
		).build();
	}

	@Override
	public String getEntryKey() {
		return _commerceProductTypeCET.getProductTypeName();
	}

	@Override
	public String getLabel(Locale locale) {
		return _commerceProductTypeCET.getProductTypeLabel();
	}

	@Override
	public String getScreenNavigationKey() {
		return CPDefinitionScreenNavigationConstants.
			SCREEN_NAVIGATION_KEY_CP_DEFINITION_GENERAL;
	}

	@Override
	public boolean isVisible(User user, CPDefinition cpDefinition) {
		if (cpDefinition == null) {
			return false;
		}

		return Objects.equals(
			_commerceProductTypeCET.getProductTypeName(),
			cpDefinition.getProductTypeName());
	}

	@Override
	public void render(
			HttpServletRequest httpServletRequest,
			HttpServletResponse httpServletResponse)
		throws IOException {

		CPDefinition cpDefinition = _cpDefinitionLocalService.fetchCPDefinition(
			ParamUtil.getLong(httpServletRequest, "cpDefinitionId"));

		if (cpDefinition == null) {
			return;
		}

		CustomElementUtil.render(
			HashMapBuilder.put(
				"cp-definition-id",
				String.valueOf(cpDefinition.getCPDefinitionId())
			).put(
				"product-id", String.valueOf(cpDefinition.getCProductId())
			).put(
				"product-type-name", cpDefinition.getProductTypeName()
			).build(),
			_commerceProductTypeCET.getCSSURLs(),
			_commerceProductTypeCET.getHTMLElementName(), httpServletResponse,
			_commerceProductTypeCET.getURLs(),
			_commerceProductTypeCET.isUseESM());
	}

	private final CommerceProductTypeCET _commerceProductTypeCET;
	private final CPDefinitionLocalService _cpDefinitionLocalService;

}