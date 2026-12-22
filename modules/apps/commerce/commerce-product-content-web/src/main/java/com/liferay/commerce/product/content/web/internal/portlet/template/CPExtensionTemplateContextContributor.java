/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.product.content.web.internal.portlet.template;

import com.liferay.commerce.product.content.web.internal.helper.CPExtensionHelper;
import com.liferay.portal.kernel.template.TemplateContextContributor;
import com.liferay.portal.vulcan.extension.ExtensionProviderRegistry;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * @author Fabian Bouché
 */
@Component(
	property = {
		"template.context.keys=cpExtensionHelper",
		"type=" + TemplateContextContributor.TYPE_GLOBAL
	},
	service = TemplateContextContributor.class
)
public class CPExtensionTemplateContextContributor
	implements TemplateContextContributor {

	@Override
	public void prepare(
		Map<String, Object> contextObjects,
		HttpServletRequest httpServletRequest) {

		contextObjects.put(
			"cpExtensionHelper",
			new CPExtensionHelper(
				_extensionProviderRegistry, httpServletRequest));
	}

	@Reference
	private ExtensionProviderRegistry _extensionProviderRegistry;

}