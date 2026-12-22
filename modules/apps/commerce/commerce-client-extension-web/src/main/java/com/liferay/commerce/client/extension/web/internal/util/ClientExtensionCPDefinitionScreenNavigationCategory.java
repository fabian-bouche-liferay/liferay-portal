/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.util;

import com.liferay.client.extension.type.CommerceProductTypeCET;
import com.liferay.commerce.client.extension.web.internal.type.deployer.Registrable;
import com.liferay.commerce.product.servlet.taglib.ui.constants.CPDefinitionScreenNavigationConstants;
import com.liferay.frontend.taglib.servlet.taglib.ScreenNavigationCategory;
import com.liferay.portal.kernel.util.HashMapDictionaryBuilder;

import java.util.Dictionary;
import java.util.Locale;

/**
 * @author Fabian Bouché
 */
public class ClientExtensionCPDefinitionScreenNavigationCategory
	implements Registrable, ScreenNavigationCategory {

	public ClientExtensionCPDefinitionScreenNavigationCategory(
		CommerceProductTypeCET commerceProductTypeCET) {

		_commerceProductTypeCET = commerceProductTypeCET;
	}

	@Override
	public String getCategoryKey() {
		return _commerceProductTypeCET.getProductTypeName();
	}

	@Override
	public Dictionary<String, Object> getDictionary() {
		return HashMapDictionaryBuilder.<String, Object>put(
			"screen.navigation.category.order", 50
		).build();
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

	private final CommerceProductTypeCET _commerceProductTypeCET;

}