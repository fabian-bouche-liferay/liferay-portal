/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.client.extension.type;

import com.liferay.client.extension.type.annotation.CETProperty;
import com.liferay.client.extension.type.annotation.CETType;

import org.osgi.annotation.versioning.ProviderType;

/**
 * @author Fabian Bouché
 */
@CETType(
	description = "Renders the products of a product type in the storefront with a custom element.",
	name = "commerceProductRenderer"
)
@ProviderType
public interface CommerceProductRendererCET extends CET {

	@CETProperty(
		defaultValue = "", label = "css-urls", name = "cssURLs",
		type = CETProperty.Type.URLList
	)
	public String getCSSURLs();

	@CETProperty(
		defaultValue = "", name = "htmlElementName",
		type = CETProperty.Type.String
	)
	public String getHTMLElementName();

	@CETProperty(
		defaultValue = "", name = "productTypeName",
		type = CETProperty.Type.String
	)
	public String getProductTypeName();

	@CETProperty(
		defaultValue = "", name = "urls", type = CETProperty.Type.URLList
	)
	public String getURLs();

	@CETProperty(
		defaultValue = "false", name = "includeDefaultRenderer",
		type = CETProperty.Type.Boolean
	)
	public boolean isIncludeDefaultRenderer();

	@CETProperty(
		defaultValue = "false", name = "useESM", type = CETProperty.Type.Boolean
	)
	public boolean isUseESM();

}