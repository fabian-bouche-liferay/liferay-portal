/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.clarity.solution;


import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Featured service plans: the products whose service plan covers claims of
 * at least 500 USD, best cover first. Liferay drops the products the buyer
 * cannot see.
 *
 * @author Fabian Bouché
 */
@RequestMapping("/commerce/product/data/source/featured-service-plans")
@RestController
public class FeaturedServicePlansDataSourceRestController
	extends ClarityBaseRestController {

	@PostMapping
	public ResponseEntity<String> post(
		@AuthenticationPrincipal Jwt jwt, @RequestBody String json) {

		JSONObject jsonObject = new JSONObject(json);

		Set<Long> productIds = new LinkedHashSet<>();

		JSONObject servicePlansJSONObject = new JSONObject(
			get(
				"Bearer " + jwt.getTokenValue(),
				UriComponentsBuilder.fromPath(
					"/o/c/serviceplans"
				).queryParam(
					"fields", "r_productToServicePlans_CProductId"
				).queryParam(
					"filter", "maxClaimValue ge " + _MINIMUM_MAX_CLAIM_VALUE
				).queryParam(
					"pageSize", 500
				).queryParam(
					"sort", "maxClaimValue:desc"
				).encode(
				).build(
				).toUri()));

		JSONArray itemsJSONArray = servicePlansJSONObject.getJSONArray("items");

		for (int i = 0; i < itemsJSONArray.length(); i++) {
			long productId = itemsJSONArray.getJSONObject(
				i
			).optLong(
				"r_productToServicePlans_CProductId"
			);

			if (productId > 0) {
				productIds.add(productId);
			}
		}

		List<Long> productIdsList = new ArrayList<>(productIds);

		int start = Math.max(0, jsonObject.optInt("start", 0));
		int end = jsonObject.optInt("end", -1);

		if ((end < 0) || (end > productIdsList.size())) {
			end = productIdsList.size();
		}

		start = Math.min(start, end);

		return ResponseEntity.ok(
			new JSONObject(
			).put(
				"items", new JSONArray(productIdsList.subList(start, end))
			).put(
				"totalCount", productIdsList.size()
			).toString());
	}

	private static final int _MINIMUM_MAX_CLAIM_VALUE = 500;

}
