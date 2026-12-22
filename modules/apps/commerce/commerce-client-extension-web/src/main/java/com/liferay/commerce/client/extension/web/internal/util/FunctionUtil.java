/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.util;

import com.liferay.commerce.model.CommerceOrder;
import com.liferay.commerce.model.CommerceOrderItem;
import com.liferay.commerce.product.model.CPDefinition;
import com.liferay.commerce.product.model.CommerceChannel;
import com.liferay.commerce.product.service.CommerceChannelLocalService;
import com.liferay.object.constants.ObjectRelationshipConstants;
import com.liferay.object.entry.util.ObjectEntryThreadLocal;
import com.liferay.object.model.ObjectDefinition;
import com.liferay.object.model.ObjectEntry;
import com.liferay.object.model.ObjectRelationship;
import com.liferay.object.service.ObjectDefinitionLocalService;
import com.liferay.object.service.ObjectEntryLocalService;
import com.liferay.object.service.ObjectRelationshipLocalService;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.catapult.PortalCatapult;
import com.liferay.portal.kernel.cache.PortalCache;
import com.liferay.portal.kernel.cache.PortalCacheHelperUtil;
import com.liferay.portal.kernel.cache.PortalCacheManagerNames;
import com.liferay.portal.kernel.dao.orm.QueryUtil;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.json.JSONArray;
import com.liferay.portal.kernel.json.JSONFactory;
import com.liferay.portal.kernel.json.JSONFactoryUtil;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.module.service.Snapshot;
import com.liferay.portal.kernel.service.ServiceContext;
import com.liferay.portal.kernel.service.ServiceContextThreadLocal;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.util.ArrayUtil;
import com.liferay.portal.kernel.util.Http;

import jakarta.servlet.http.HttpServletRequest;

import java.io.Serializable;

import java.math.BigDecimal;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Builds the payloads that commerce function client extensions receive, and
 * calls them.
 *
 * @author Fabian Bouché
 */
public class FunctionUtil {

	/**
	 * Returns a map that lives as long as the current portal request, or an
	 * empty map that nothing keeps outside of a request.
	 */
	public static Map<String, Object> getAttributes() {
		HttpServletRequest httpServletRequest = _getHttpServletRequest();

		if (httpServletRequest == null) {
			return new HashMap<>();
		}

		Map<String, Object> attributes =
			(Map<String, Object>)httpServletRequest.getAttribute(
				FunctionUtil.class.getName());

		if (attributes == null) {
			attributes = new ConcurrentHashMap<>();

			httpServletRequest.setAttribute(
				FunctionUtil.class.getName(), attributes);
		}

		return attributes;
	}

	/**
	 * Returns the payload of a cart line. Each name of
	 * <code>nestedFields</code> is a relationship from Order Item: the object
	 * entries it relates to the line are added under that name, with all their
	 * fields, so that the function does not have to read them back.
	 */
	public static JSONObject getOrderItemJSONObject(
			CommerceOrderItem commerceOrderItem, String[] nestedFields)
		throws PortalException {

		CPDefinition cpDefinition = commerceOrderItem.getCPDefinition();

		JSONObject jsonObject = JSONUtil.put(
			"cpDefinitionId", cpDefinition.getCPDefinitionId()
		).put(
			"id", commerceOrderItem.getCommerceOrderItemId()
		).put(
			"json", commerceOrderItem.getJson()
		).put(
			"productId", commerceOrderItem.getCProductId()
		).put(
			"productTypeName", cpDefinition.getProductTypeName()
		).put(
			"quantity", toString(commerceOrderItem.getQuantity())
		).put(
			"sku", commerceOrderItem.getSku()
		).put(
			"skuId", commerceOrderItem.getCPInstanceId()
		);

		if (ArrayUtil.isEmpty(nestedFields)) {
			return jsonObject;
		}

		ObjectDefinitionLocalService objectDefinitionLocalService =
			_objectDefinitionLocalServiceSnapshot.get();

		ObjectDefinition objectDefinition =
			objectDefinitionLocalService.fetchObjectDefinitionByClassName(
				commerceOrderItem.getCompanyId(),
				CommerceOrderItem.class.getName());

		if (objectDefinition == null) {
			return jsonObject;
		}

		for (String nestedField : nestedFields) {
			jsonObject.put(
				nestedField,
				_getRelatedObjectEntriesJSONArray(
					commerceOrderItem.getCommerceOrderItemId(), nestedField,
					objectDefinition));
		}

		return jsonObject;
	}

	public static JSONArray getOrderItemsJSONArray(
			CommerceOrder commerceOrder, JSONFactory jsonFactory,
			String[] nestedFields)
		throws PortalException {

		JSONArray jsonArray = jsonFactory.createJSONArray();

		for (CommerceOrderItem commerceOrderItem :
				commerceOrder.getCommerceOrderItems()) {

			jsonArray.put(
				getOrderItemJSONObject(commerceOrderItem, nestedFields));
		}

		return jsonArray;
	}

	public static JSONObject getOrderJSONObject(
			CommerceChannelLocalService commerceChannelLocalService,
			CommerceOrder commerceOrder)
		throws PortalException {

		JSONObject jsonObject = JSONUtil.put(
			"accountId", commerceOrder.getCommerceAccountId()
		).put(
			"currencyCode", commerceOrder.getCommerceCurrencyCode()
		).put(
			"externalReferenceCode", commerceOrder.getExternalReferenceCode()
		).put(
			"id", commerceOrder.getCommerceOrderId()
		).put(
			"orderStatus", commerceOrder.getOrderStatus()
		);

		CommerceChannel commerceChannel =
			commerceChannelLocalService.getCommerceChannelByGroupId(
				commerceOrder.getGroupId());

		return jsonObject.put(
			"channelId", commerceChannel.getCommerceChannelId());
	}

	/**
	 * Calls a function client extension and logs the call at the INFO level:
	 * the operation, its duration, the outcome and the portal request that
	 * caused it, so that the calls a page or an API request costs can be
	 * counted.
	 *
	 * <p>
	 * Within one portal request, a call with the same payload to the same
	 * function returns the first answer without calling again. Liferay asks
	 * the same question several times while it serves one request: a discount
	 * rule for each price it computes, an order rule for its verdict and then
	 * for its message. A failed call is not remembered.
	 * </p>
	 *
	 * <p>
	 * With a positive <code>cacheTimeToLive</code>, in seconds, the answer is
	 * also kept for later requests. The payload is part of the key, so a cart
	 * whose content changes asks again. Only a function whose answer depends
	 * on its payload alone should declare it.
	 * </p>
	 */
	public static JSONObject launch(
			int cacheTimeToLive, long companyId, JSONFactory jsonFactory,
			String oAuth2ApplicationExternalReferenceCode, String operation,
			JSONObject payloadJSONObject, PortalCatapult portalCatapult,
			String resourcePath, UserLocalService userLocalService)
		throws Exception {

		HttpServletRequest httpServletRequest = _getHttpServletRequest();

		Map<String, Object> attributes = getAttributes();

		String key = StringBundler.concat(
			FunctionUtil.class.getName(), StringPool.POUND, companyId,
			StringPool.POUND, oAuth2ApplicationExternalReferenceCode,
			StringPool.POUND, resourcePath, StringPool.POUND,
			payloadJSONObject);

		JSONObject jsonObject = (JSONObject)attributes.get(key);

		if (jsonObject != null) {
			_logCached(httpServletRequest, operation, "cached", resourcePath);

			return jsonObject;
		}

		if (cacheTimeToLive > 0) {
			String json = _portalCache.get(key);

			if (json != null) {
				jsonObject = jsonFactory.createJSONObject(json);

				attributes.put(key, jsonObject);

				_logCached(
					httpServletRequest, operation, "cached-ttl", resourcePath);

				return jsonObject;
			}
		}

		long startTime = System.nanoTime();

		String outcome = "error";

		try {
			User user = userLocalService.getUserByScreenName(
				companyId, "default-service-account");

			jsonObject = jsonFactory.createJSONObject(
				new String(
					portalCatapult.launch(
						companyId, Http.Method.POST,
						oAuth2ApplicationExternalReferenceCode,
						payloadJSONObject, resourcePath, user.getUserId()
					).get()));

			attributes.put(key, jsonObject);

			if (cacheTimeToLive > 0) {
				_portalCache.put(key, jsonObject.toString(), cacheTimeToLive);
			}

			outcome = "ok";

			return jsonObject;
		}
		finally {
			if (_log.isInfoEnabled()) {
				_log.info(
					StringBundler.concat(
						"Function call ", operation, " ", resourcePath, " ",
						(System.nanoTime() - startTime) / 1000000, " ms ",
						outcome, " caused by ", _getCause(httpServletRequest)));
			}
		}
	}

	/**
	 * Logs a call that was not made because an earlier answer of the same
	 * request already holds its result.
	 */
	public static void logAnswered(String operation, String resourcePath) {
		if (_log.isInfoEnabled()) {
			_log.info(
				StringBundler.concat(
					"Function call ", operation, " ", resourcePath,
					" 0 ms cached caused by ",
					_getCause(_getHttpServletRequest())));
		}
	}

	public static String toString(BigDecimal quantity) {
		if (quantity == null) {
			return StringPool.BLANK;
		}

		return quantity.stripTrailingZeros(
		).toPlainString();
	}

	private static String _getCause(HttpServletRequest httpServletRequest) {
		if (httpServletRequest != null) {
			return httpServletRequest.getMethod() + " " +
				httpServletRequest.getRequestURI();
		}

		Thread thread = Thread.currentThread();

		return "thread " + thread.getName();
	}

	private static HttpServletRequest _getHttpServletRequest() {
		ServiceContext serviceContext =
			ServiceContextThreadLocal.getServiceContext();

		if (serviceContext == null) {
			return null;
		}

		return serviceContext.getRequest();
	}

	/**
	 * Returns the object entries related to the cart line through the given
	 * relationship. The payload goes from the portal to a function the
	 * administrator configured, so the entries are read without the
	 * permissions of the current user.
	 */
	private static JSONArray _getRelatedObjectEntriesJSONArray(
			long commerceOrderItemId, String objectRelationshipName,
			ObjectDefinition objectDefinition)
		throws PortalException {

		JSONArray jsonArray = JSONFactoryUtil.createJSONArray();

		ObjectRelationshipLocalService objectRelationshipLocalService =
			_objectRelationshipLocalServiceSnapshot.get();

		ObjectRelationship objectRelationship =
			objectRelationshipLocalService.
				fetchObjectRelationshipByObjectDefinitionId1(
					objectDefinition.getObjectDefinitionId(),
					objectRelationshipName);

		if ((objectRelationship == null) ||
			(!Objects.equals(
				objectRelationship.getType(),
				ObjectRelationshipConstants.TYPE_ONE_TO_MANY) &&
			 !Objects.equals(
				 objectRelationship.getType(),
				 ObjectRelationshipConstants.TYPE_ONE_TO_ONE))) {

			if (_log.isWarnEnabled()) {
				_log.warn(
					"No one to many relationship from Order Item is named " +
						objectRelationshipName);
			}

			return jsonArray;
		}

		List<ObjectEntry> objectEntries = null;

		boolean skipObjectEntryResourcePermission =
			ObjectEntryThreadLocal.isSkipObjectEntryResourcePermission();

		try {
			ObjectEntryThreadLocal.setSkipObjectEntryResourcePermission(true);

			ObjectEntryLocalService objectEntryLocalService =
				_objectEntryLocalServiceSnapshot.get();

			objectEntries = objectEntryLocalService.getRelatedObjectEntries(
				0, objectRelationship.getObjectRelationshipId(), null, true,
				commerceOrderItemId, true, null, QueryUtil.ALL_POS,
				QueryUtil.ALL_POS, null);
		}
		finally {
			ObjectEntryThreadLocal.setSkipObjectEntryResourcePermission(
				skipObjectEntryResourcePermission);
		}

		for (ObjectEntry objectEntry : objectEntries) {
			JSONObject jsonObject = JSONUtil.put(
				"externalReferenceCode", objectEntry.getExternalReferenceCode()
			).put(
				"id", objectEntry.getObjectEntryId()
			);

			Map<String, Serializable> values = objectEntry.getValues();

			for (Map.Entry<String, Serializable> entry : values.entrySet()) {
				jsonObject.put(entry.getKey(), entry.getValue());
			}

			jsonArray.put(jsonObject);
		}

		return jsonArray;
	}

	private static void _logCached(
		HttpServletRequest httpServletRequest, String operation, String outcome,
		String resourcePath) {

		if (_log.isInfoEnabled()) {
			_log.info(
				StringBundler.concat(
					"Function call ", operation, " ", resourcePath, " 0 ms ",
					outcome, " caused by ", _getCause(httpServletRequest)));
		}
	}

	private static final Log _log = LogFactoryUtil.getLog(FunctionUtil.class);

	private static final Snapshot<ObjectDefinitionLocalService>
		_objectDefinitionLocalServiceSnapshot = new Snapshot<>(
			FunctionUtil.class, ObjectDefinitionLocalService.class);
	private static final Snapshot<ObjectEntryLocalService>
		_objectEntryLocalServiceSnapshot = new Snapshot<>(
			FunctionUtil.class, ObjectEntryLocalService.class);
	private static final Snapshot<ObjectRelationshipLocalService>
		_objectRelationshipLocalServiceSnapshot = new Snapshot<>(
			FunctionUtil.class, ObjectRelationshipLocalService.class);
	private static final PortalCache<String, String> _portalCache =
		PortalCacheHelperUtil.getPortalCache(
			PortalCacheManagerNames.SINGLE_VM, FunctionUtil.class.getName());

}