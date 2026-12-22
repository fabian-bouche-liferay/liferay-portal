/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.clarity.solution;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import java.time.Duration;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.json.JSONObject;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Gives the exchange rate between two currencies from the rates the European
 * Central Bank publishes once a day, through Frankfurter. A rate is kept for an
 * hour.
 *
 * @author Fabian Bouché
 */
@RequestMapping("/commerce/exchange/rate/provider")
@RestController
public class ExchangeRateProviderRestController
	extends ClarityBaseRestController {

	@PostMapping
	public ResponseEntity<String> post(
		@AuthenticationPrincipal Jwt jwt, @RequestBody String json) {

		JSONObject jsonObject = new JSONObject(json);

		String primaryCurrencyCode = jsonObject.optString(
			"primaryCurrencyCode");
		String secondaryCurrencyCode = jsonObject.optString(
			"secondaryCurrencyCode");

		if (!_pattern.matcher(
				primaryCurrencyCode
			).matches() ||
			!_pattern.matcher(
				secondaryCurrencyCode
			).matches()) {

			return ResponseEntity.badRequest(
			).build();
		}

		String key = primaryCurrencyCode + "/" + secondaryCurrencyCode;

		long now = System.currentTimeMillis();

		Rate rate = _rates.get(key);

		if ((rate == null) || (rate.expirationTime < now)) {
			String value = _fetchRate(
				primaryCurrencyCode, secondaryCurrencyCode);

			if (value == null) {
				return ResponseEntity.ok(
					new JSONObject(
					).toString());
			}

			rate = new Rate(now + _TIME_TO_LIVE, value);

			_rates.put(key, rate);
		}

		return ResponseEntity.ok(
			new JSONObject(
			).put(
				"rate", rate.value
			).toString());
	}

	private String _fetchRate(
		String primaryCurrencyCode, String secondaryCurrencyCode) {

		try {
			HttpResponse<String> httpResponse = _httpClient.send(
				HttpRequest.newBuilder(
					URI.create(
						String.format(
							"https://api.frankfurter.dev/v1/latest?from=%s&" +
								"to=%s",
							primaryCurrencyCode, secondaryCurrencyCode))
				).timeout(
					Duration.ofSeconds(10)
				).GET(
				).build(),
				HttpResponse.BodyHandlers.ofString());

			if (httpResponse.statusCode() != 200) {
				_log.warn(
					"Unable to get the exchange rate from " +
						primaryCurrencyCode + " to " + secondaryCurrencyCode +
							": HTTP " + httpResponse.statusCode());

				return null;
			}

			JSONObject ratesJSONObject = new JSONObject(
				httpResponse.body()
			).optJSONObject(
				"rates"
			);

			if ((ratesJSONObject == null) ||
				!ratesJSONObject.has(secondaryCurrencyCode)) {

				return null;
			}

			return ratesJSONObject.getBigDecimal(
				secondaryCurrencyCode
			).toPlainString();
		}
		catch (Exception exception) {
			_log.warn(
				"Unable to get the exchange rate from " + primaryCurrencyCode +
					" to " + secondaryCurrencyCode,
				exception);

			return null;
		}
	}

	private static final long _TIME_TO_LIVE = Duration.ofHours(
		1
	).toMillis();

	private static final Log _log = LogFactory.getLog(
		ExchangeRateProviderRestController.class);

	private static final HttpClient _httpClient = HttpClient.newBuilder(
	).connectTimeout(
		Duration.ofSeconds(5)
	).followRedirects(
		HttpClient.Redirect.NORMAL
	).build();
	private static final Pattern _pattern = Pattern.compile("[A-Z]{3}");
	private static final Map<String, Rate> _rates = new ConcurrentHashMap<>();

	private record Rate(long expirationTime, String value) {
	}

}
