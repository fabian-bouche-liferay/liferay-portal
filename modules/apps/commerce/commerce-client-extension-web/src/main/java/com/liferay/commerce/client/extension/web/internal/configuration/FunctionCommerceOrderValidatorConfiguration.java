/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.configuration;

import aQute.bnd.annotation.metatype.Meta;

import com.liferay.portal.configuration.metatype.annotations.ExtendedObjectClassDefinition;

/**
 * @author Fabian Bouché
 */
@ExtendedObjectClassDefinition(generateUI = false)
@Meta.OCD(
	factory = true,
	id = "com.liferay.commerce.client.extension.web.internal.configuration.FunctionCommerceOrderValidatorConfiguration"
)
public interface FunctionCommerceOrderValidatorConfiguration {

	@Meta.AD(deflt = "0", required = false)
	public int cacheTimeToLive();

	@Meta.AD(required = false)
	public String[] nestedFields();

	@Meta.AD
	public String oAuth2ApplicationExternalReferenceCode();

	@Meta.AD(deflt = "100", required = false)
	public int priority();

	@Meta.AD(required = false)
	public String[] productTypeNames();

	@Meta.AD
	public String resourcePath();

}