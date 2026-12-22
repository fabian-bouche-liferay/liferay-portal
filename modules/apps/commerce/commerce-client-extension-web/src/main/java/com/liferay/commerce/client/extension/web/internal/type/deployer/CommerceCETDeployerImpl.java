/**
 * SPDX-FileCopyrightText: (c) 2024 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.type.deployer;

import com.liferay.client.extension.constants.ClientExtensionEntryConstants;
import com.liferay.client.extension.type.CET;
import com.liferay.client.extension.type.CommerceCheckoutStepCET;
import com.liferay.client.extension.type.CommerceProductRendererCET;
import com.liferay.client.extension.type.CommerceProductTypeCET;
import com.liferay.client.extension.type.deployer.CommerceCETDeployer;
import com.liferay.commerce.client.extension.web.internal.util.ClientExtensionCPContentListEntryRenderer;
import com.liferay.commerce.client.extension.web.internal.util.ClientExtensionCPContentRenderer;
import com.liferay.commerce.client.extension.web.internal.util.ClientExtensionCPDefinitionScreenNavigationCategory;
import com.liferay.commerce.client.extension.web.internal.util.ClientExtensionCPDefinitionScreenNavigationEntry;
import com.liferay.commerce.client.extension.web.internal.util.ClientExtensionCPType;
import com.liferay.commerce.client.extension.web.internal.util.ClientExtensionCommerceCheckoutStep;
import com.liferay.commerce.payment.service.CommercePaymentMethodGroupRelLocalService;
import com.liferay.commerce.product.content.render.CPContentRenderer;
import com.liferay.commerce.product.content.render.list.entry.CPContentListEntryRenderer;
import com.liferay.commerce.product.service.CPDefinitionLocalService;
import com.liferay.commerce.product.type.CPType;
import com.liferay.commerce.util.CommerceCheckoutStep;
import com.liferay.frontend.taglib.servlet.taglib.ScreenNavigationCategory;
import com.liferay.frontend.taglib.servlet.taglib.ScreenNavigationEntry;
import com.liferay.oauth.client.LocalOAuthClient;
import com.liferay.oauth2.provider.service.OAuth2ApplicationLocalService;
import com.liferay.portal.catapult.PortalCatapult;
import com.liferay.portal.kernel.json.JSONFactory;
import com.liferay.portal.kernel.service.UserService;
import com.liferay.portal.kernel.util.Http;

import jakarta.servlet.ServletContext;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceRegistration;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * @author Andrea Sbarra
 */
@Component(service = CommerceCETDeployer.class)
public class CommerceCETDeployerImpl implements CommerceCETDeployer {

	@Override
	public List<ServiceRegistration<?>> deploy(CET cet) {
		if (Objects.equals(
				cet.getType(),
				ClientExtensionEntryConstants.TYPE_COMMERCE_PRODUCT_RENDERER)) {

			return Arrays.asList(
				_register(
					CPContentRenderer.class,
					new ClientExtensionCPContentRenderer(
						(CommerceProductRendererCET)cet,
						_defaultCPContentRenderer)));
		}

		if (Objects.equals(
				cet.getType(),
				ClientExtensionEntryConstants.TYPE_COMMERCE_PRODUCT_TYPE)) {

			CommerceProductTypeCET commerceProductTypeCET =
				(CommerceProductTypeCET)cet;

			return Arrays.asList(
				_register(
					CPContentListEntryRenderer.class,
					new ClientExtensionCPContentListEntryRenderer(
						commerceProductTypeCET,
						_defaultCPContentListEntryRenderer)),
				_register(
					CPType.class,
					new ClientExtensionCPType(commerceProductTypeCET)),
				_register(
					ScreenNavigationCategory.class,
					new ClientExtensionCPDefinitionScreenNavigationCategory(
						commerceProductTypeCET)),
				_register(
					ScreenNavigationEntry.class,
					new ClientExtensionCPDefinitionScreenNavigationEntry(
						commerceProductTypeCET, _cpDefinitionLocalService)));
		}

		return Arrays.asList(
			_register(
				CommerceCheckoutStep.class,
				new ClientExtensionCommerceCheckoutStep(
					(CommerceCheckoutStepCET)cet,
					_commercePaymentMethodGroupRelLocalService, _http,
					_jsonFactory, _localOAuthClient,
					_oAuth2ApplicationLocalService, _portalCatapult,
					_servletContext, _userService)));
	}

	@Activate
	protected void activate(BundleContext bundleContext) {
		_bundleContext = bundleContext;
	}

	private <T extends Registrable> ServiceRegistration<?> _register(
		Class<? super T> clazz, T registrable) {

		return _bundleContext.registerService(
			clazz, registrable, registrable.getDictionary());
	}

	private BundleContext _bundleContext;

	@Reference
	private CommercePaymentMethodGroupRelLocalService
		_commercePaymentMethodGroupRelLocalService;

	@Reference
	private CPDefinitionLocalService _cpDefinitionLocalService;

	@Reference(
		target = "(commerce.product.content.list.entry.renderer.key=list-entry-default)"
	)
	private CPContentListEntryRenderer _defaultCPContentListEntryRenderer;

	@Reference(target = "(commerce.product.content.renderer.key=default)")
	private CPContentRenderer _defaultCPContentRenderer;

	@Reference
	private Http _http;

	@Reference
	private JSONFactory _jsonFactory;

	@Reference
	private LocalOAuthClient _localOAuthClient;

	@Reference
	private OAuth2ApplicationLocalService _oAuth2ApplicationLocalService;

	@Reference
	private PortalCatapult _portalCatapult;

	@Reference(
		target = "(osgi.web.symbolicname=com.liferay.commerce.client.extension.web)"
	)
	private ServletContext _servletContext;

	@Reference
	private UserService _userService;

}