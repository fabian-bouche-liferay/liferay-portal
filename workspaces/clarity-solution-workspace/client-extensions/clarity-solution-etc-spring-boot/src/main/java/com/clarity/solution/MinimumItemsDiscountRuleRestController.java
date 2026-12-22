/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.clarity.solution;

import java.math.BigDecimal;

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
 * The discount applies once the cart holds at least the rule's minimum number
 * of items, its <code>typeSettings</code>.
 *
 * @author Fabian Bouché
 */
@RequestMapping("/commerce/discount/rule/minimum-items")
@RestController
public class MinimumItemsDiscountRuleRestController
	extends ClarityBaseRestController {

	@PostMapping
	public ResponseEntity<String> post(
		@AuthenticationPrincipal Jwt jwt, @RequestBody String json) {

		JSONObject jsonObject = new JSONObject(json);

		BigDecimal minimumItems = _toBigDecimal(
			jsonObject.getJSONObject(
				"rule"
			).optString(
				"typeSettings"
			));

		BigDecimal quantity = BigDecimal.ZERO;

		JSONArray orderItemsJSONArray = jsonObject.optJSONArray("orderItems");

		for (int i = 0;
			 (orderItemsJSONArray != null) && (i < orderItemsJSONArray.length());
			 i++) {

			quantity = quantity.add(
				_toBigDecimal(
					orderItemsJSONArray.getJSONObject(
						i
					).optString(
						"quantity"
					)));
		}

		return ResponseEntity.ok(
			new JSONObject(
			).put(
				"valid",
				(orderItemsJSONArray != null) &&
				(minimumItems.signum() > 0) &&
				(quantity.compareTo(minimumItems) >= 0)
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

}
