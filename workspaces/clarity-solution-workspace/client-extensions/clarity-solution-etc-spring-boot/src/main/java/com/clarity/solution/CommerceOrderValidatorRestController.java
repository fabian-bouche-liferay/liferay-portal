/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.clarity.solution;


import java.math.BigDecimal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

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
 * A theater ticket can only be added to a cart with the seats the buyer chose
 * on the seating plan, carried by the cart line's <code>seats</code> option.
 *
 * <ul>
 * <li>
 * <code>addOrderItem</code>: seats are chosen, one per ticket, exist in the
 * category of the SKU, and are free
 * </li>
 * <li>
 * <code>orderItem</code>: the quantity stays equal to the number of seats
 * </li>
 * <li>
 * <code>order</code>: before checkout, every seat of every line is held by a
 * seat reservation; the answer also holds the verdict of each theater line, so
 * that Liferay does not call again for each line, and the seat reservations
 * come with the payload
 * </li>
 * </ul>
 *
 * @author Fabian Bouché
 */
@RequestMapping("/commerce/order/validator")
@RestController
public class CommerceOrderValidatorRestController extends ClarityBaseRestController {

	@PostMapping
	public ResponseEntity<String> post(
		@AuthenticationPrincipal Jwt jwt, @RequestBody String json) {

		JSONObject jsonObject = new JSONObject(json);

		String type = jsonObject.getString("type");

		if (_log.isInfoEnabled()) {
			_log.info("Validating " + type + ": " + json);
		}

		String message = null;

		if (type.equals("addOrderItem")) {
			message = _validateAddOrderItem(
				jwt, jsonObject.getJSONObject("orderItem"));
		}
		else if (type.equals("orderItem")) {
			message = _validateOrderItem(jsonObject.getJSONObject("orderItem"));
		}
		else if (type.equals("order")) {
			return ResponseEntity.ok(
				_validateOrder(
					jwt, jsonObject.getJSONArray("orderItems")
				).toString());
		}

		if (message != null) {
			if (_log.isInfoEnabled()) {
				_log.info("Invalid: " + message);
			}

			return ResponseEntity.ok(
				new JSONObject(
				).put(
					"message", message
				).put(
					"valid", false
				).toString());
		}

		return ResponseEntity.ok(
			new JSONObject(
			).put(
				"valid", true
			).toString());
	}

	/**
	 * Returns the number of seats each theater line holds. When Liferay sends
	 * the seat reservations of each line (<code>nestedFields:
	 * orderItemToSeatReservations</code>), they are counted from the payload;
	 * otherwise, they are read with one request.
	 */
	private Map<Long, Integer> _getSeatReservationsCounts(
		Jwt jwt, List<JSONObject> orderItemJSONObjects) {

		Map<Long, Integer> seatReservationsCounts = new HashMap<>();

		List<Long> orderItemIds = new ArrayList<>();

		for (JSONObject orderItemJSONObject : orderItemJSONObjects) {
			JSONArray seatReservationsJSONArray =
				orderItemJSONObject.optJSONArray(
					_NESTED_FIELD_SEAT_RESERVATIONS);

			if (seatReservationsJSONArray != null) {
				seatReservationsCounts.put(
					orderItemJSONObject.getLong("id"),
					seatReservationsJSONArray.length());
			}
			else {
				orderItemIds.add(orderItemJSONObject.getLong("id"));
			}
		}

		if (orderItemIds.isEmpty()) {
			return seatReservationsCounts;
		}

		JSONObject jsonObject = new JSONObject(
			get(
				"Bearer " + jwt.getTokenValue(),
				TheaterRestUtil.getSeatReservationsURI(orderItemIds)));

		JSONArray itemsJSONArray = jsonObject.getJSONArray("items");

		for (int i = 0; i < itemsJSONArray.length(); i++) {
			seatReservationsCounts.merge(
				itemsJSONArray.getJSONObject(
					i
				).getLong(
					"r_orderItemToSeatReservations_commerceOrderItemId"
				),
				1, Integer::sum);
		}

		return seatReservationsCounts;
	}

	private String _validateAddOrderItem(
		Jwt jwt, JSONObject orderItemJSONObject) {

		String json = orderItemJSONObject.optString("json");

		List<String> seatNumbers = TheaterRestUtil.getSeatNumbers(json);

		if (seatNumbers.isEmpty()) {
			return "Choose your seats on the seating plan before adding " +
				"tickets to the cart.";
		}

		if (new HashSet<>(
				seatNumbers
			).size() != seatNumbers.size()) {

			return "Each seat can only be chosen once.";
		}

		BigDecimal quantity = orderItemJSONObject.getBigDecimal("quantity");

		if (quantity.compareTo(BigDecimal.valueOf(seatNumbers.size())) != 0) {
			return String.format(
				"%d seats chosen for %s tickets: choose one seat per ticket.",
				seatNumbers.size(), quantity.toPlainString());
		}

		long productId = orderItemJSONObject.getLong("productId");
		String category = TheaterRestUtil.getSeatCategory(json);

		Map<String, String> seatCategories = new HashMap<>();

		JSONArray seatsJSONArray = new JSONObject(
			get(
				"Bearer " + jwt.getTokenValue(),
				TheaterRestUtil.getTheaterSeatsURI(productId, seatNumbers))
		).getJSONArray(
			"items"
		);

		for (int i = 0; i < seatsJSONArray.length(); i++) {
			JSONObject seatJSONObject = seatsJSONArray.getJSONObject(i);

			seatCategories.put(
				seatJSONObject.getString("seatNumber"),
				seatJSONObject.getString("category"));
		}

		for (String seatNumber : seatNumbers) {
			String seatCategory = seatCategories.get(seatNumber);

			if (seatCategory == null) {
				return "Seat " + seatNumber + " does not exist.";
			}

			if (!seatCategory.equalsIgnoreCase(category)) {
				return String.format(
					"Seat %s is in category %s, not %s.", seatNumber,
					seatCategory.toUpperCase(), category.toUpperCase());
			}
		}

		List<String> seatKeys = new ArrayList<>();

		for (String seatNumber : seatNumbers) {
			seatKeys.add(TheaterRestUtil.getSeatKey(productId, seatNumber));
		}

		JSONArray seatReservationsJSONArray = new JSONObject(
			get(
				"Bearer " + jwt.getTokenValue(),
				TheaterRestUtil.getSeatReservationsBySeatKeysURI(seatKeys))
		).getJSONArray(
			"items"
		);

		List<String> takenSeatNumbers = new ArrayList<>();

		for (int i = 0; i < seatReservationsJSONArray.length(); i++) {
			takenSeatNumbers.add(
				seatReservationsJSONArray.getJSONObject(
					i
				).getString(
					"seatNumber"
				));
		}

		Collections.sort(takenSeatNumbers);

		if (!takenSeatNumbers.isEmpty()) {
			return "Already taken: " + String.join(", ", takenSeatNumbers) +
				". Choose other seats.";
		}

		return null;
	}

	/**
	 * Validates the order and each of its theater lines in one call: Liferay
	 * does not call again for the lines found in <code>orderItems</code>.
	 * The seats held by every line are counted with one request.
	 */
	private JSONObject _validateOrder(
		Jwt jwt, JSONArray orderItemsJSONArray) {

		List<JSONObject> orderItemJSONObjects = new ArrayList<>();

		for (int i = 0; i < orderItemsJSONArray.length(); i++) {
			JSONObject orderItemJSONObject = orderItemsJSONArray.getJSONObject(
				i);

			if (TheaterRestUtil.PRODUCT_TYPE_NAME.equals(
					orderItemJSONObject.optString("productTypeName"))) {

				orderItemJSONObjects.add(orderItemJSONObject);
			}
		}

		Map<Long, Integer> seatReservationsCounts =
			_getSeatReservationsCounts(jwt, orderItemJSONObjects);

		String message = null;
		JSONObject orderItemsJSONObject = new JSONObject();

		for (JSONObject orderItemJSONObject : orderItemJSONObjects) {
			long orderItemId = orderItemJSONObject.getLong("id");

			String orderItemMessage = _validateOrderItem(orderItemJSONObject);

			orderItemsJSONObject.put(
				String.valueOf(orderItemId),
				new JSONObject(
				).put(
					"message", orderItemMessage
				).put(
					"valid", orderItemMessage == null
				));

			BigDecimal quantity = orderItemJSONObject.getBigDecimal(
				"quantity");
			int seatReservationsCount = seatReservationsCounts.getOrDefault(
				orderItemId, 0);

			if ((message == null) &&
				(quantity.compareTo(BigDecimal.valueOf(seatReservationsCount)) !=
					0)) {

				message = String.format(
					"%s: %s tickets but %d seats held. Remove the line and " +
						"choose the seats again.",
					orderItemJSONObject.getString("sku"),
					quantity.toPlainString(), seatReservationsCount);
			}
		}

		if ((message != null) && _log.isInfoEnabled()) {
			_log.info("Invalid: " + message);
		}

		return new JSONObject(
		).put(
			"message", message
		).put(
			"orderItems", orderItemsJSONObject
		).put(
			"valid", message == null
		);
	}

	private String _validateOrderItem(JSONObject orderItemJSONObject) {
		List<String> seatNumbers = TheaterRestUtil.getSeatNumbers(
			orderItemJSONObject.optString("json"));

		BigDecimal quantity = orderItemJSONObject.getBigDecimal("quantity");

		if (quantity.compareTo(BigDecimal.valueOf(seatNumbers.size())) != 0) {
			return String.format(
				"The number of %s tickets is set by the seats chosen (%s). " +
					"Choose seats on the seating plan to change it.",
				orderItemJSONObject.getString("sku"),
				String.join(", ", seatNumbers));
		}

		return null;
	}

	private static final String _NESTED_FIELD_SEAT_RESERVATIONS =
		"orderItemToSeatReservations";

	private static final Log _log = LogFactory.getLog(
		CommerceOrderValidatorRestController.class);

}
