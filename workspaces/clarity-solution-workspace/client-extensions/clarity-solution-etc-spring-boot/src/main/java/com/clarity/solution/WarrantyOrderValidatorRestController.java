/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.clarity.solution;


import java.util.HashSet;
import java.util.Set;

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
 * The one year warranty and the lifetime warranty cover the same products, so
 * an order holds at most one of them. The <code>order</code> call answers for
 * every line, so that Liferay does not call again for each line.
 *
 * @author Fabian Bouché
 */
@RequestMapping("/commerce/order/validator/warranty")
@RestController
public class WarrantyOrderValidatorRestController extends ClarityBaseRestController {

	@PostMapping
	public ResponseEntity<String> post(
		@AuthenticationPrincipal Jwt jwt, @RequestBody String json) {

		JSONObject jsonObject = new JSONObject(json);

		Set<String> skus = new HashSet<>();

		JSONArray orderItemsJSONArray = jsonObject.optJSONArray("orderItems");

		for (int i = 0;
			 (orderItemsJSONArray != null) && (i < orderItemsJSONArray.length());
			 i++) {

			skus.add(
				orderItemsJSONArray.getJSONObject(
					i
				).optString(
					"sku"
				));
		}

		String type = jsonObject.optString("type");

		JSONObject orderItemJSONObject = jsonObject.optJSONObject("orderItem");

		if (orderItemJSONObject != null) {
			skus.add(orderItemJSONObject.optString("sku"));
		}

		boolean conflict =
			skus.contains(_WARRANTY_1YR_SKU) &&
			skus.contains(_WARRANTY_LFT_SKU);

		JSONObject responseJSONObject = new JSONObject();

		if (type.equals("order")) {

			// The conflict is reported once, on the order: the lines are
			// valid on their own, and Liferay does not call again for them

			JSONObject orderItemsJSONObject = new JSONObject();

			for (int i = 0;
				 (orderItemsJSONArray != null) &&
				 (i < orderItemsJSONArray.length());
				 i++) {

				orderItemsJSONObject.put(
					String.valueOf(
						orderItemsJSONArray.getJSONObject(
							i
						).getLong(
							"id"
						)),
					new JSONObject(
					).put(
						"valid", true
					));
			}

			responseJSONObject.put("orderItems", orderItemsJSONObject);
		}
		else if ((orderItemJSONObject != null) &&
				 !_isWarranty(orderItemJSONObject.optString("sku"))) {

			conflict = false;
		}

		if (!conflict) {
			return ResponseEntity.ok(
				responseJSONObject.put(
					"valid", true
				).toString());
		}

		String message = String.format(
			"You cannot combine %s and %s in the same order.",
			_WARRANTY_LFT_SKU, _WARRANTY_1YR_SKU);

		if (_log.isInfoEnabled()) {
			_log.info("Invalid " + type + ": " + message);
		}

		return ResponseEntity.ok(
			responseJSONObject.put(
				"message", message
			).put(
				"valid", false
			).toString());
	}

	private boolean _isWarranty(String sku) {
		return _WARRANTY_1YR_SKU.equals(sku) || _WARRANTY_LFT_SKU.equals(sku);
	}

	private static final String _WARRANTY_1YR_SKU = "WARRANTY-1YR";

	private static final String _WARRANTY_LFT_SKU = "WARRANTY-LFT";

	private static final Log _log = LogFactory.getLog(
		WarrantyOrderValidatorRestController.class);

}
