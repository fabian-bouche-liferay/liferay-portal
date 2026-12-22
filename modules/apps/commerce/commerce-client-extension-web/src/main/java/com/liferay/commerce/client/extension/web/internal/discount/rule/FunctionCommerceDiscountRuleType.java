/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.discount.rule;

import com.liferay.account.model.AccountEntry;
import com.liferay.commerce.client.extension.web.internal.configuration.FunctionCommerceDiscountRuleTypeConfiguration;
import com.liferay.commerce.client.extension.web.internal.util.FunctionUtil;
import com.liferay.commerce.context.CommerceContext;
import com.liferay.commerce.currency.model.CommerceCurrency;
import com.liferay.commerce.discount.model.CommerceDiscountRule;
import com.liferay.commerce.discount.rule.type.CommerceDiscountRuleType;
import com.liferay.commerce.discount.rule.type.CommerceDiscountRuleTypeJSPContributor;
import com.liferay.commerce.discount.service.CommerceDiscountRuleLocalService;
import com.liferay.commerce.model.CommerceOrder;
import com.liferay.commerce.product.service.CommerceChannelLocalService;
import com.liferay.osgi.util.configuration.ConfigurationFactoryUtil;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.catapult.PortalCatapult;
import com.liferay.portal.configuration.metatype.bnd.util.ConfigurableUtil;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.json.JSONFactory;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.service.CompanyLocalService;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.theme.PortletDisplay;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.GetterUtil;
import com.liferay.portal.kernel.util.HashMapDictionaryBuilder;
import com.liferay.portal.kernel.util.HtmlUtil;
import com.liferay.portal.kernel.util.Validator;
import com.liferay.portal.kernel.util.WebKeys;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.PrintWriter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceRegistration;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.ConfigurationPolicy;
import org.osgi.service.component.annotations.Deactivate;
import org.osgi.service.component.annotations.Reference;

/**
 * Lets a microservice client extension decide whether a discount rule is met.
 *
 * <p>
 * The rule's setting is a single free value, labeled by
 * <code>settingLabel</code>. The microservice receives the buyer's context
 * (<code>accountId</code>, <code>channelId</code>, <code>currencyCode</code>),
 * the cart when there is one (<code>order</code>, <code>orderItems</code>) and
 * the rule (<code>rule.typeSettings</code>), and answers
 * <code>{"valid": boolean}</code>. A rule that cannot be evaluated is not met.
 * </p>
 *
 * <p>
 * Liferay evaluates the rules of a discount each time it prices a product for
 * the buyer, so this is called often: on the product pages and on every cart
 * change.
 * </p>
 *
 * @author Fabian Bouché
 */
@Component(
	configurationPid = "com.liferay.commerce.client.extension.web.internal.configuration.FunctionCommerceDiscountRuleTypeConfiguration",
	configurationPolicy = ConfigurationPolicy.REQUIRE, service = {}
)
public class FunctionCommerceDiscountRuleType
	implements CommerceDiscountRuleType,
			   CommerceDiscountRuleTypeJSPContributor {

	@Override
	public boolean evaluate(
			CommerceDiscountRule commerceDiscountRule,
			CommerceContext commerceContext)
		throws PortalException {

		if ((_companyId != 0) &&
			(_companyId != commerceDiscountRule.getCompanyId())) {

			return false;
		}

		try {
			JSONObject payloadJSONObject = JSONUtil.put(
				"channelId", commerceContext.getCommerceChannelId()
			).put(
				"rule",
				JSONUtil.put(
					"discountId", commerceDiscountRule.getCommerceDiscountId()
				).put(
					"id", commerceDiscountRule.getCommerceDiscountRuleId()
				).put(
					"typeSettings",
					commerceDiscountRule.getSettingsProperty(
						commerceDiscountRule.getType())
				)
			);

			AccountEntry accountEntry = commerceContext.getAccountEntry();

			if (accountEntry != null) {
				payloadJSONObject.put(
					"accountId", accountEntry.getAccountEntryId());
			}

			CommerceCurrency commerceCurrency =
				commerceContext.getCommerceCurrency();

			if (commerceCurrency != null) {
				payloadJSONObject.put(
					"currencyCode", commerceCurrency.getCode());
			}

			CommerceOrder commerceOrder = commerceContext.getCommerceOrder();

			if (commerceOrder != null) {
				payloadJSONObject.put(
					"order",
					FunctionUtil.getOrderJSONObject(
						_commerceChannelLocalService, commerceOrder)
				).put(
					"orderItems",
					FunctionUtil.getOrderItemsJSONArray(
						commerceOrder, _jsonFactory,
						_functionCommerceDiscountRuleTypeConfiguration.
							nestedFields())
				);
			}

			JSONObject jsonObject = FunctionUtil.launch(
				_functionCommerceDiscountRuleTypeConfiguration.
					cacheTimeToLive(),
				commerceDiscountRule.getCompanyId(), _jsonFactory,
				_functionCommerceDiscountRuleTypeConfiguration.
					oAuth2ApplicationExternalReferenceCode(),
				StringBundler.concat(
					"commerceDiscountRule ", _key, " evaluate"),
				payloadJSONObject, _portalCatapult,
				_functionCommerceDiscountRuleTypeConfiguration.resourcePath(),
				_userLocalService);

			return jsonObject.getBoolean("valid");
		}
		catch (Exception exception) {
			_log.error(exception);

			return false;
		}
	}

	@Override
	public String getKey() {
		return _key;
	}

	@Override
	public String getLabel(Locale locale) {
		return _label;
	}

	@Override
	public void render(
			long commerceDiscountId, long commerceDiscountRuleId,
			HttpServletRequest httpServletRequest,
			HttpServletResponse httpServletResponse)
		throws Exception {

		String settingLabel =
			_functionCommerceDiscountRuleTypeConfiguration.settingLabel();

		if (Validator.isNull(settingLabel)) {
			return;
		}

		ThemeDisplay themeDisplay =
			(ThemeDisplay)httpServletRequest.getAttribute(
				WebKeys.THEME_DISPLAY);

		PortletDisplay portletDisplay = themeDisplay.getPortletDisplay();

		String id = portletDisplay.getNamespace() + "typeSettings";

		String value = StringPool.BLANK;

		CommerceDiscountRule commerceDiscountRule =
			_commerceDiscountRuleLocalService.fetchCommerceDiscountRule(
				commerceDiscountRuleId);

		if (commerceDiscountRule != null) {
			value = GetterUtil.getString(
				commerceDiscountRule.getSettingsProperty(
					commerceDiscountRule.getType()));
		}

		PrintWriter printWriter = httpServletResponse.getWriter();

		printWriter.write(
			StringBundler.concat(
				"<div class=\"form-group\"><label for=\"",
				HtmlUtil.escapeAttribute(id), "\">",
				HtmlUtil.escape(settingLabel),
				"</label><input class=\"form-control\" id=\"",
				HtmlUtil.escapeAttribute(id), "\" name=\"",
				HtmlUtil.escapeAttribute(id), "\" type=\"text\" value=\"",
				HtmlUtil.escapeAttribute(value), "\" /></div>"));
	}

	@Override
	public boolean validate(String typeSettings) {
		return true;
	}

	@Activate
	protected void activate(
			BundleContext bundleContext, Map<String, Object> properties)
		throws Exception {

		_companyId = ConfigurationFactoryUtil.getCompanyId(
			_companyLocalService, properties);
		_functionCommerceDiscountRuleTypeConfiguration =
			ConfigurableUtil.createConfigurable(
				FunctionCommerceDiscountRuleTypeConfiguration.class,
				properties);
		_key =
			"function#" +
				ConfigurationFactoryUtil.getExternalReferenceCode(properties);
		_label = GetterUtil.getString(properties.get("name"));

		_serviceRegistrations.add(
			bundleContext.registerService(
				CommerceDiscountRuleType.class, this,
				HashMapDictionaryBuilder.<String, Object>put(
					"commerce.discount.rule.type.key", _key
				).put(
					"commerce.discount.rule.type.order",
					_functionCommerceDiscountRuleTypeConfiguration.order()
				).build()));
		_serviceRegistrations.add(
			bundleContext.registerService(
				CommerceDiscountRuleTypeJSPContributor.class, this,
				HashMapDictionaryBuilder.<String, Object>put(
					"commerce.discount.rule.type.jsp.contributor.key", _key
				).build()));
	}

	@Deactivate
	protected void deactivate() {
		for (ServiceRegistration<?> serviceRegistration :
				_serviceRegistrations) {

			serviceRegistration.unregister();
		}

		_serviceRegistrations.clear();
	}

	private static final Log _log = LogFactoryUtil.getLog(
		FunctionCommerceDiscountRuleType.class);

	@Reference
	private CommerceChannelLocalService _commerceChannelLocalService;

	@Reference
	private CommerceDiscountRuleLocalService _commerceDiscountRuleLocalService;

	private long _companyId;

	@Reference
	private CompanyLocalService _companyLocalService;

	private volatile FunctionCommerceDiscountRuleTypeConfiguration
		_functionCommerceDiscountRuleTypeConfiguration;

	@Reference
	private JSONFactory _jsonFactory;

	private String _key;
	private String _label;

	@Reference
	private PortalCatapult _portalCatapult;

	private final List<ServiceRegistration<?>> _serviceRegistrations =
		new ArrayList<>();

	@Reference
	private UserLocalService _userLocalService;

}