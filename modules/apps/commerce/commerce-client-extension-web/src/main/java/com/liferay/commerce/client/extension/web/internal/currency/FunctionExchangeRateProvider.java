/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.currency;

import com.liferay.commerce.client.extension.web.internal.configuration.FunctionExchangeRateProviderConfiguration;
import com.liferay.commerce.client.extension.web.internal.util.FunctionUtil;
import com.liferay.commerce.currency.model.CommerceCurrency;
import com.liferay.commerce.currency.util.ExchangeRateProvider;
import com.liferay.osgi.util.configuration.ConfigurationFactoryUtil;
import com.liferay.petra.string.StringBundler;
import com.liferay.portal.catapult.PortalCatapult;
import com.liferay.portal.configuration.metatype.bnd.util.ConfigurableUtil;
import com.liferay.portal.kernel.json.JSONFactory;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.service.CompanyLocalService;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.util.GetterUtil;
import com.liferay.portal.kernel.util.HashMapDictionaryBuilder;
import com.liferay.portal.kernel.util.StringUtil;
import com.liferay.portal.kernel.util.Validator;

import java.math.BigDecimal;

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
 * Lets a microservice client extension give the exchange rates of the
 * currencies of a company.
 *
 * <p>
 * The microservice receives the codes of the primary currency
 * (<code>primaryCurrencyCode</code>) and of the currency to convert to
 * (<code>secondaryCurrencyCode</code>), and answers with the rate in
 * <code>rate</code>. An answer without a positive rate keeps the current rate.
 * </p>
 *
 * @author Fabian Bouché
 */
@Component(
	configurationPid = "com.liferay.commerce.client.extension.web.internal.configuration.FunctionExchangeRateProviderConfiguration",
	configurationPolicy = ConfigurationPolicy.REQUIRE, service = {}
)
public class FunctionExchangeRateProvider implements ExchangeRateProvider {

	@Override
	public BigDecimal getExchangeRate(
			CommerceCurrency primaryCommerceCurrency,
			CommerceCurrency secondaryCommerceCurrency)
		throws Exception {

		String primaryCurrencyCode = StringUtil.toUpperCase(
			primaryCommerceCurrency.getCode());
		String secondaryCurrencyCode = StringUtil.toUpperCase(
			secondaryCommerceCurrency.getCode());

		if (primaryCurrencyCode.equals(secondaryCurrencyCode)) {
			return BigDecimal.ONE;
		}

		long companyId = primaryCommerceCurrency.getCompanyId();

		if ((_companyId != 0) && (_companyId != companyId)) {
			return BigDecimal.ZERO;
		}

		JSONObject jsonObject = FunctionUtil.launch(
			0, companyId, _jsonFactory,
			_functionExchangeRateProviderConfiguration.
				oAuth2ApplicationExternalReferenceCode(),
			"commerceExchangeRateProvider " + _key,
			JSONUtil.put(
				"primaryCurrencyCode", primaryCurrencyCode
			).put(
				"secondaryCurrencyCode", secondaryCurrencyCode
			),
			_portalCatapult,
			_functionExchangeRateProviderConfiguration.resourcePath(),
			_userLocalService);

		String rate = jsonObject.getString("rate");

		if (Validator.isNull(rate)) {
			throw new IllegalStateException(
				StringBundler.concat(
					"No exchange rate from ", primaryCurrencyCode, " to ",
					secondaryCurrencyCode));
		}

		return new BigDecimal(rate);
	}

	/**
	 * Returns the name of the client extension, so that the administrator
	 * does not have to recognize the provider by its key.
	 */
	@Override
	public String getLabel(Locale locale) {
		return _name;
	}

	@Activate
	protected void activate(
			BundleContext bundleContext, Map<String, Object> properties)
		throws Exception {

		_companyId = ConfigurationFactoryUtil.getCompanyId(
			_companyLocalService, properties);
		_functionExchangeRateProviderConfiguration =
			ConfigurableUtil.createConfigurable(
				FunctionExchangeRateProviderConfiguration.class, properties);

		_key =
			"function#" +
				ConfigurationFactoryUtil.getExternalReferenceCode(properties);

		_name = GetterUtil.getString(properties.get("name"), _key);

		_serviceRegistration = bundleContext.registerService(
			ExchangeRateProvider.class, this,
			HashMapDictionaryBuilder.<String, Object>put(
				"commerce.exchange.provider.key", _key
			).build());
	}

	@Deactivate
	protected void deactivate() {
		if (_serviceRegistration != null) {
			_serviceRegistration.unregister();

			_serviceRegistration = null;
		}
	}

	private long _companyId;

	@Reference
	private CompanyLocalService _companyLocalService;

	private volatile FunctionExchangeRateProviderConfiguration
		_functionExchangeRateProviderConfiguration;

	@Reference
	private JSONFactory _jsonFactory;

	private String _key;
	private String _name;

	@Reference
	private PortalCatapult _portalCatapult;

	private ServiceRegistration<ExchangeRateProvider> _serviceRegistration;

	@Reference
	private UserLocalService _userLocalService;

}