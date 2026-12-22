/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.clarity.solution;


import java.math.BigDecimal;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * An order meets the rule when its items add up to at least the rule's
 * <code>minimum-quantity</code> setting.
 *
 * @author Fabian Bouché
 */
@RequestMapping("/commerce/order/rule/minimum-quantity")
@RestController
public class MinimumQuantityOrderRuleRestController extends ClarityBaseRestController {

	@PostMapping
	public ResponseEntity<String> post(
		@AuthenticationPrincipal Jwt jwt, @RequestBody String json) {

		JSONObject jsonObject = new JSONObject(json);

		JSONObject settingsJSONObject = jsonObject.optJSONObject("settings");

		BigDecimal minimumQuantity = _toBigDecimal(
			(settingsJSONObject == null) ? null :
				settingsJSONObject.optString("minimum-quantity"));

		BigDecimal orderQuantity = BigDecimal.ZERO;

		JSONArray orderItemsJSONArray = jsonObject.optJSONArray("orderItems");

		for (int i = 0;
			 (orderItemsJSONArray != null) && (i < orderItemsJSONArray.length());
			 i++) {

			JSONObject orderItemJSONObject = orderItemsJSONArray.getJSONObject(
				i);

			orderQuantity = orderQuantity.add(
				_toBigDecimal(orderItemJSONObject.optString("quantity")));
		}

		if (minimumQuantity.compareTo(orderQuantity) <= 0) {
			return ResponseEntity.ok(
				new JSONObject(
				).put(
					"valid", true
				).toString());
		}

		BigDecimal delta = minimumQuantity.subtract(orderQuantity);

		String message = String.format(
			"Add %s more %s to reach the minimum order quantity of %s.",
			delta.stripTrailingZeros(
			).toPlainString(),
			(delta.compareTo(BigDecimal.ONE) == 0) ? "item" : "items",
			minimumQuantity.stripTrailingZeros(
			).toPlainString());

		if (_log.isInfoEnabled()) {
			_log.info("Invalid order: " + message);
		}

		return ResponseEntity.ok(
			new JSONObject(
			).put(
				"message", message
			).put(
				"valid", false
			).toString());
	}

	private BigDecimal _toBigDecimal(String value) {
		try {
			return new BigDecimal(value.trim());
		}
		catch (Exception exception) {
			return BigDecimal.ZERO;
		}
	}

	private static final Log _log = LogFactory.getLog(
		MinimumQuantityOrderRuleRestController.class);

}
