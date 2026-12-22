/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.order;

import com.liferay.commerce.client.extension.web.internal.configuration.FunctionCommerceOrderValidatorConfiguration;
import com.liferay.commerce.client.extension.web.internal.util.FunctionUtil;
import com.liferay.commerce.model.CommerceOrder;
import com.liferay.commerce.model.CommerceOrderItem;
import com.liferay.commerce.order.CommerceOrderValidator;
import com.liferay.commerce.order.CommerceOrderValidatorResult;
import com.liferay.commerce.product.model.CPDefinition;
import com.liferay.commerce.product.model.CPInstance;
import com.liferay.commerce.product.service.CommerceChannelLocalService;
import com.liferay.osgi.util.configuration.ConfigurationFactoryUtil;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.catapult.PortalCatapult;
import com.liferay.portal.configuration.metatype.bnd.util.ConfigurableUtil;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.json.JSONArray;
import com.liferay.portal.kernel.json.JSONFactory;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.language.Language;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.service.CompanyLocalService;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.util.ArrayUtil;
import com.liferay.portal.kernel.util.HashMapDictionaryBuilder;
import com.liferay.portal.kernel.util.LocaleUtil;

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
 * Delegates commerce order validation to a microservice client extension.
 *
 * <p>
 * Commerce validates an order item before it is added, every time it is
 * written, and validates the whole order before checkout. The microservice
 * receives the phase in the <code>type</code> attribute of the payload
 * (<code>addOrderItem</code>, <code>orderItem</code> or <code>order</code>),
 * with every item of the order in <code>orderItems</code>, and answers with
 * <code>valid</code> and an optional <code>message</code>.
 * </p>
 *
 * <p>
 * Commerce validates an order by validating the order, then each of its
 * items, which costs one call per item. A microservice that answers the
 * <code>order</code> call with the verdict of every item, as
 * <code>orderItems: {"&lt;id&gt;": {"valid": ..., "message": ...}}</code>,
 * is not called again for the items of the same order in the same request.
 * An item missing from that object is valid.
 * </p>
 *
 * @author Fabian Bouché
 */
@Component(
	configurationPid = "com.liferay.commerce.client.extension.web.internal.configuration.FunctionCommerceOrderValidatorConfiguration",
	configurationPolicy = ConfigurationPolicy.REQUIRE, service = {}
)
public class FunctionCommerceOrderValidator implements CommerceOrderValidator {

	@Override
	public String getKey() {
		return _key;
	}

	@Override
	public CommerceOrderValidatorResult validate(
			Locale locale, CommerceOrder commerceOrder)
		throws PortalException {

		if (!_isAllowedCompany(commerceOrder.getCompanyId())) {
			return new CommerceOrderValidatorResult(true);
		}

		boolean allowed = false;

		for (CommerceOrderItem commerceOrderItem :
				commerceOrder.getCommerceOrderItems()) {

			if (_isAllowedProductType(commerceOrderItem.getCPDefinition())) {
				allowed = true;

				break;
			}
		}

		if (!allowed) {
			return new CommerceOrderValidatorResult(true);
		}

		JSONArray orderItemsJSONArray = FunctionUtil.getOrderItemsJSONArray(
			commerceOrder, _jsonFactory,
			_functionCommerceOrderValidatorConfiguration.nestedFields());

		JSONObject jsonObject = _launch(
			JSONUtil.put("order", _getOrderJSONObject(commerceOrder)), locale,
			orderItemsJSONArray, "order");

		JSONObject orderItemsJSONObject = jsonObject.getJSONObject(
			"orderItems");

		if (orderItemsJSONObject != null) {
			Map<String, Object> attributes = FunctionUtil.getAttributes();

			attributes.put(
				_getOrderItemsKey(commerceOrder, orderItemsJSONArray),
				orderItemsJSONObject);
		}

		return _toCommerceOrderValidatorResult(0, jsonObject);
	}

	@Override
	public CommerceOrderValidatorResult validate(
			Locale locale, CommerceOrder commerceOrder, CPInstance cpInstance,
			String json, BigDecimal quantity, boolean child)
		throws PortalException {

		if (!_isAllowedCompany(commerceOrder.getCompanyId()) ||
			(cpInstance == null)) {

			return new CommerceOrderValidatorResult(true);
		}

		CPDefinition cpDefinition = cpInstance.getCPDefinition();

		if (!_isAllowedProductType(cpDefinition)) {
			return new CommerceOrderValidatorResult(true);
		}

		return _validate(
			0,
			JSONUtil.put(
				"order", _getOrderJSONObject(commerceOrder)
			).put(
				"orderItem",
				JSONUtil.put(
					"child", child
				).put(
					"cpDefinitionId", cpDefinition.getCPDefinitionId()
				).put(
					"json", json
				).put(
					"productId", cpDefinition.getCProductId()
				).put(
					"productTypeName", cpDefinition.getProductTypeName()
				).put(
					"quantity", FunctionUtil.toString(quantity)
				).put(
					"sku", cpInstance.getSku()
				).put(
					"skuId", cpInstance.getCPInstanceId()
				)
			),
			commerceOrder, locale, "addOrderItem");
	}

	@Override
	public CommerceOrderValidatorResult validate(
			Locale locale, CommerceOrderItem commerceOrderItem)
		throws PortalException {

		if (!_isAllowedCompany(commerceOrderItem.getCompanyId()) ||
			!_isAllowedProductType(commerceOrderItem.getCPDefinition())) {

			return new CommerceOrderValidatorResult(true);
		}

		CommerceOrder commerceOrder = commerceOrderItem.getCommerceOrder();

		JSONArray orderItemsJSONArray = FunctionUtil.getOrderItemsJSONArray(
			commerceOrder, _jsonFactory,
			_functionCommerceOrderValidatorConfiguration.nestedFields());

		Map<String, Object> attributes = FunctionUtil.getAttributes();

		JSONObject orderItemsJSONObject = (JSONObject)attributes.get(
			_getOrderItemsKey(commerceOrder, orderItemsJSONArray));

		if (orderItemsJSONObject != null) {
			FunctionUtil.logAnswered(
				StringBundler.concat(
					"commerceOrderValidator ", _key, " orderItem"),
				_functionCommerceOrderValidatorConfiguration.resourcePath());

			JSONObject jsonObject = orderItemsJSONObject.getJSONObject(
				String.valueOf(commerceOrderItem.getCommerceOrderItemId()));

			if (jsonObject == null) {
				return new CommerceOrderValidatorResult(true);
			}

			return _toCommerceOrderValidatorResult(
				commerceOrderItem.getCommerceOrderItemId(), jsonObject);
		}

		return _validate(
			commerceOrderItem.getCommerceOrderItemId(),
			JSONUtil.put(
				"order", _getOrderJSONObject(commerceOrder)
			).put(
				"orderItem",
				FunctionUtil.getOrderItemJSONObject(
					commerceOrderItem,
					_functionCommerceOrderValidatorConfiguration.nestedFields())
			),
			commerceOrder, locale, "orderItem");
	}

	@Activate
	protected void activate(
			BundleContext bundleContext, Map<String, Object> properties)
		throws Exception {

		_companyId = ConfigurationFactoryUtil.getCompanyId(
			_companyLocalService, properties);

		_functionCommerceOrderValidatorConfiguration =
			ConfigurableUtil.createConfigurable(
				FunctionCommerceOrderValidatorConfiguration.class, properties);
		_key =
			"function#" +
				ConfigurationFactoryUtil.getExternalReferenceCode(properties);

		_serviceRegistration = bundleContext.registerService(
			CommerceOrderValidator.class, this,
			HashMapDictionaryBuilder.<String, Object>put(
				"commerce.order.validator.key", _key
			).put(
				"commerce.order.validator.priority",
				_functionCommerceOrderValidatorConfiguration.priority()
			).build());
	}

	@Deactivate
	protected void deactivate() {
		if (_serviceRegistration != null) {
			_serviceRegistration.unregister();

			_serviceRegistration = null;
		}
	}

	private String _getOrderItemsKey(
		CommerceOrder commerceOrder, JSONArray orderItemsJSONArray) {

		return StringBundler.concat(
			FunctionCommerceOrderValidator.class.getName(), StringPool.POUND,
			_key, StringPool.POUND, commerceOrder.getCommerceOrderId(),
			StringPool.POUND, orderItemsJSONArray);
	}

	private JSONObject _getOrderJSONObject(CommerceOrder commerceOrder)
		throws PortalException {

		return FunctionUtil.getOrderJSONObject(
			_commerceChannelLocalService, commerceOrder);
	}

	private boolean _isAllowedCompany(long companyId) {
		if ((_companyId == 0) || (_companyId == companyId)) {
			return true;
		}

		return false;
	}

	private boolean _isAllowedProductType(CPDefinition cpDefinition) {
		String[] productTypeNames =
			_functionCommerceOrderValidatorConfiguration.productTypeNames();

		if (ArrayUtil.isEmpty(productTypeNames) ||
			((cpDefinition != null) &&
			 ArrayUtil.contains(
				 productTypeNames, cpDefinition.getProductTypeName()))) {

			return true;
		}

		return false;
	}

	private JSONObject _launch(
		JSONObject payloadJSONObject, Locale locale,
		JSONArray orderItemsJSONArray, String type) {

		try {
			payloadJSONObject.put(
				"languageId", LocaleUtil.toLanguageId(locale)
			).put(
				"orderItems", orderItemsJSONArray
			).put(
				"type", type
			);

			return FunctionUtil.launch(
				_functionCommerceOrderValidatorConfiguration.cacheTimeToLive(),
				_companyId, _jsonFactory,
				_functionCommerceOrderValidatorConfiguration.
					oAuth2ApplicationExternalReferenceCode(),
				StringBundler.concat(
					"commerceOrderValidator ", _key, " ", type),
				payloadJSONObject, _portalCatapult,
				_functionCommerceOrderValidatorConfiguration.resourcePath(),
				_userLocalService);
		}
		catch (Exception exception) {
			_log.error(exception);

			// Fail closed: an order that cannot be validated cannot be
			// checked out

			return JSONUtil.put(
				"message", _language.get(locale, "an-unexpected-error-occurred")
			).put(
				"valid", false
			);
		}
	}

	private CommerceOrderValidatorResult _toCommerceOrderValidatorResult(
		long commerceOrderItemId, JSONObject jsonObject) {

		if (jsonObject.getBoolean("valid", true)) {
			return new CommerceOrderValidatorResult(true);
		}

		return new CommerceOrderValidatorResult(
			commerceOrderItemId, false, jsonObject.getString("message"));
	}

	private CommerceOrderValidatorResult _validate(
			long commerceOrderItemId, JSONObject payloadJSONObject,
			CommerceOrder commerceOrder, Locale locale, String type)
		throws PortalException {

		return _toCommerceOrderValidatorResult(
			commerceOrderItemId,
			_launch(
				payloadJSONObject, locale,
				FunctionUtil.getOrderItemsJSONArray(
					commerceOrder, _jsonFactory,
					_functionCommerceOrderValidatorConfiguration.
						nestedFields()),
				type));
	}

	private static final Log _log = LogFactoryUtil.getLog(
		FunctionCommerceOrderValidator.class);

	@Reference
	private CommerceChannelLocalService _commerceChannelLocalService;

	private long _companyId;

	@Reference
	private CompanyLocalService _companyLocalService;

	private volatile FunctionCommerceOrderValidatorConfiguration
		_functionCommerceOrderValidatorConfiguration;

	@Reference
	private JSONFactory _jsonFactory;

	private String _key;

	@Reference
	private Language _language;

	@Reference
	private PortalCatapult _portalCatapult;

	private ServiceRegistration<CommerceOrderValidator> _serviceRegistration;

	@Reference
	private UserLocalService _userLocalService;

}