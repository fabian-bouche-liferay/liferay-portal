/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.client.extension.type.internal.factory;

import com.liferay.client.extension.exception.ClientExtensionEntryTypeSettingsException;
import com.liferay.client.extension.type.CommerceProductRendererCET;
import com.liferay.client.extension.type.internal.CommerceProductRendererCETImpl;
import com.liferay.petra.string.CharPool;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.util.ParamUtil;
import com.liferay.portal.kernel.util.StringUtil;
import com.liferay.portal.kernel.util.UnicodeProperties;
import com.liferay.portal.kernel.util.UnicodePropertiesBuilder;
import com.liferay.portal.kernel.util.Validator;

import jakarta.portlet.PortletRequest;

import java.util.Date;
import java.util.Properties;

/**
 * @author Fabian Bouché
 */
public class CommerceProductRendererCETImplFactoryImpl
	extends BaseCETImplFactoryImpl<CommerceProductRendererCET> {

	public CommerceProductRendererCETImplFactoryImpl() {
		super(CommerceProductRendererCET.class);
	}

	@Override
	public CommerceProductRendererCET create(
		String baseURL, long companyId, Date createDate, String description,
		String externalReferenceCode, Date modifiedDate, String name,
		Properties properties, boolean readOnly, String sourceCodeURL,
		int status, UnicodeProperties typeSettingsUnicodeProperties) {

		return new CommerceProductRendererCETImpl(
			baseURL, companyId, createDate, description, externalReferenceCode,
			modifiedDate, name, properties, readOnly, sourceCodeURL, status,
			typeSettingsUnicodeProperties);
	}

	@Override
	public UnicodeProperties getUnicodeProperties(
		PortletRequest portletRequest) {

		return UnicodePropertiesBuilder.create(
			true
		).put(
			"cssURLs",
			StringUtil.merge(
				ParamUtil.getStringValues(portletRequest, "cssURLs"),
				StringPool.NEW_LINE)
		).put(
			"htmlElementName",
			ParamUtil.getString(portletRequest, "htmlElementName")
		).put(
			"includeDefaultRenderer",
			ParamUtil.getBoolean(portletRequest, "includeDefaultRenderer")
		).put(
			"productTypeName",
			ParamUtil.getString(portletRequest, "productTypeName")
		).put(
			"urls",
			StringUtil.merge(
				ParamUtil.getStringValues(portletRequest, "urls"),
				StringPool.NEW_LINE)
		).put(
			"useESM", ParamUtil.getBoolean(portletRequest, "useESM")
		).build();
	}

	@Override
	public void validate(
			CommerceProductRendererCET newCET,
			CommerceProductRendererCET oldCET)
		throws PortalException {

		String htmlElementName = newCET.getHTMLElementName();

		if (Validator.isNull(htmlElementName)) {
			throw new ClientExtensionEntryTypeSettingsException(
				"HTML element name is null",
				"please-enter-an-html-element-name");
		}

		if (htmlElementName.indexOf(CharPool.DASH) == -1) {
			throw new ClientExtensionEntryTypeSettingsException(
				"HTML element name must contain at least one hyphen",
				"html-element-name-must-contain-at-least-one-hyphen");
		}

		if (Validator.isNull(newCET.getProductTypeName())) {
			throw new ClientExtensionEntryTypeSettingsException(
				"Product type name is null",
				"please-enter-a-product-type-name");
		}

		String urls = newCET.getURLs();

		if (Validator.isNull(urls)) {
			throw new ClientExtensionEntryTypeSettingsException(
				"At least one JavaScript URL is required",
				"please-enter-at-least-one-javascript-url");
		}

		for (String url : urls.split(StringPool.NEW_LINE)) {
			if (!Validator.isUrl(url, true)) {
				throw new ClientExtensionEntryTypeSettingsException(
					"Invalid JavaScript URL: " + url,
					"javascript-url-x-is-invalid", url);
			}
		}
	}

}