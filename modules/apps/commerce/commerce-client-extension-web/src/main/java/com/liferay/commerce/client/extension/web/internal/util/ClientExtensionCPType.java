/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.util;

import com.liferay.client.extension.type.CommerceProductTypeCET;
import com.liferay.commerce.client.extension.web.internal.type.deployer.Registrable;
import com.liferay.commerce.product.type.CPType;
import com.liferay.portal.kernel.util.HashMapDictionaryBuilder;

import java.util.Dictionary;
import java.util.Locale;

/**
 * @author Fabian Bouché
 */
public class ClientExtensionCPType implements CPType, Registrable {

	public ClientExtensionCPType(
		CommerceProductTypeCET commerceProductTypeCET) {

		_commerceProductTypeCET = commerceProductTypeCET;
	}

	@Override
	public void deleteCPDefinition(long cpDefinitionId) {
	}

	@Override
	public Dictionary<String, Object> getDictionary() {
		return HashMapDictionaryBuilder.<String, Object>put(
			"commerce.product.type.display.order", 100
		).put(
			"commerce.product.type.name",
			_commerceProductTypeCET.getProductTypeName()
		).build();
	}

	@Override
	public String getLabel(Locale locale) {
		return _commerceProductTypeCET.getProductTypeLabel();
	}

	@Override
	public String getName() {
		return _commerceProductTypeCET.getProductTypeName();
	}

	private final CommerceProductTypeCET _commerceProductTypeCET;

}