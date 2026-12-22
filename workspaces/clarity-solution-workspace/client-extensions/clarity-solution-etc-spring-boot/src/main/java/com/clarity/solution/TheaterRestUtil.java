/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.clarity.solution;

import java.net.URI;
import java.net.URLEncoder;

import java.nio.charset.StandardCharsets;

import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;

import org.springframework.web.util.UriComponentsBuilder;

/**
 * @author Fabian Bouché
 */
public class TheaterRestUtil {

	public static final String PRODUCT_TYPE_NAME = "theater-show";

	/**
	 * Returns the seat category the cart line was added with: the value of
	 * the SKU contributor option <code>seat-category</code>.
	 */
	public static String getSeatCategory(String json) {
		JSONObject jsonObject = _getOption(json, _OPTION_KEY_SEAT_CATEGORY);

		if (jsonObject == null) {
			return null;
		}

		JSONArray jsonArray = jsonObject.optJSONArray("value");

		if ((jsonArray == null) || jsonArray.isEmpty()) {
			return null;
		}

		return jsonArray.getString(0);
	}

	public static String getSeatKey(long productId, String seatNumber) {
		return productId + "-" + seatNumber;
	}

	/**
	 * Returns the seats the buyer chose on the seating plan: the value of the
	 * text option <code>seats</code> of the cart line.
	 */
	public static List<String> getSeatNumbers(String json) {
		List<String> seatNumbers = new ArrayList<>();

		JSONObject jsonObject = _getOption(json, _OPTION_KEY_SEATS);

		if (jsonObject == null) {
			return seatNumbers;
		}

		JSONArray jsonArray = jsonObject.optJSONArray("value");

		if (jsonArray == null) {
			return seatNumbers;
		}

		for (int i = 0; i < jsonArray.length(); i++) {
			String seatNumber = jsonArray.optString(i);

			if (!seatNumber.isBlank()) {
				seatNumbers.add(seatNumber.trim());
			}
		}

		return seatNumbers;
	}

	/**
	 * Returns the URI of the seat reservations of the given cart lines, with
	 * only the line each reservation belongs to.
	 */
	public static URI getSeatReservationsURI(List<Long> orderItemIds) {
		List<String> values = new ArrayList<>();

		for (long orderItemId : orderItemIds) {
			values.add("'" + orderItemId + "'");
		}

		return toURI(
			"/o/c/seatreservations?fields=" +
				"r_orderItemToSeatReservations_commerceOrderItemId" +
					"&pageSize=500&filter=" +
						encode(
							"r_orderItemToSeatReservations_commerceOrderItemId " +
								"in (" + String.join(", ", values) + ")"));
	}

	/**
	 * Returns the URI of the seat reservations that hold any of the given
	 * seats, with only their seat number.
	 */
	public static URI getSeatReservationsBySeatKeysURI(List<String> seatKeys) {
		return toURI(
			"/o/c/seatreservations?fields=seatNumber&pageSize=500&filter=" +
				encode("seatKey in (" + _quote(seatKeys) + ")"));
	}

	/**
	 * Returns the URI of the given seats of a show, with only their number
	 * and category.
	 */
	public static URI getTheaterSeatsURI(
		long productId, List<String> seatNumbers) {

		return toURI(
			"/o/c/theaterseats?fields=category,seatNumber&pageSize=500" +
				"&filter=" +
					encode(
						"r_productToTheaterSeats_CProductId eq '" + productId +
							"' and seatNumber in (" + _quote(seatNumbers) +
								")"));
	}

	public static URI toURI(String path) {
		return UriComponentsBuilder.fromUriString(
			path
		).build(
			true
		).toUri();
	}

	private static String encode(String value) {
		return URLEncoder.encode(
			value, StandardCharsets.UTF_8
		).replace(
			"+", "%20"
		);
	}

	private static JSONObject _getOption(String json, String key) {
		if ((json == null) || !json.trim().startsWith("[")) {
			return null;
		}

		JSONArray jsonArray = new JSONArray(json);

		for (int i = 0; i < jsonArray.length(); i++) {
			JSONObject jsonObject = jsonArray.optJSONObject(i);

			if ((jsonObject != null) &&
				key.equals(jsonObject.optString("key"))) {

				return jsonObject;
			}
		}

		return null;
	}

	private static String _quote(List<String> values) {
		List<String> quotedValues = new ArrayList<>();

		for (String value : values) {
			quotedValues.add("'" + value.replace("'", "''") + "'");
		}

		return String.join(", ", quotedValues);
	}

	private static final String _OPTION_KEY_SEAT_CATEGORY = "seat-category";

	private static final String _OPTION_KEY_SEATS = "seats";

}
