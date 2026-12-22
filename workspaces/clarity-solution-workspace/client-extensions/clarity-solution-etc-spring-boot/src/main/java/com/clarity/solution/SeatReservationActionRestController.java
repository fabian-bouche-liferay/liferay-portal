/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.clarity.solution;

import com.liferay.client.extension.util.spring.boot3.client.LiferayOAuth2AccessTokenManager;

import java.util.List;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.json.JSONObject;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Holds the seats of a new theater cart line, as the After Add action of
 * Order Item.
 *
 * <p>
 * The seats come from the <code>seats</code> option of the line, which the
 * order validator checked before the line was added: they exist in the
 * category of the SKU and were free. Each seat is held by a seat reservation
 * of the cart's account, created with the service account, since buyers cannot
 * create seat reservations: they can only see and delete those of their
 * accounts, which removing a cart line does. If a seat was taken in between,
 * the unique seat key refuses its reservation, and the line is removed with
 * the seats it already holds: the buyer sees the line missing from the cart
 * and chooses again.
 * </p>
 *
 * @author Fabian Bouché
 */
@RequestMapping("/object/action/seat-reservation")
@RestController
public class SeatReservationActionRestController
	extends ClarityBaseRestController {

	@PostMapping
	public ResponseEntity<String> post(@RequestBody String json) {
		JSONObject orderItemJSONObject = new JSONObject(
			json
		).optJSONObject(
			"modelCommerceOrderItem"
		);

		if (orderItemJSONObject == null) {
			return new ResponseEntity<>(HttpStatus.OK);
		}

		List<String> seatNumbers = TheaterRestUtil.getSeatNumbers(
			orderItemJSONObject.optString("json"));

		if (seatNumbers.isEmpty()) {
			return new ResponseEntity<>(HttpStatus.OK);
		}

		String authorization =
			_liferayOAuth2AccessTokenManager.getAuthorization(
				"clarity-solution-etc-spring-boot-oahs");

		long accountId = new JSONObject(
			get(
				authorization,
				TheaterRestUtil.toURI(
					"/o/headless-commerce-admin-order/v1.0/orders/" +
						orderItemJSONObject.getLong("commerceOrderId") +
							"?fields=accountId"))
		).getLong(
			"accountId"
		);
		long orderItemId = orderItemJSONObject.getLong("commerceOrderItemId");
		long productId = orderItemJSONObject.getLong("CProductId");

		for (String seatNumber : seatNumbers) {
			try {
				post(
					authorization,
					new JSONObject(
					).put(
						"r_accountToSeatReservations_accountEntryId", accountId
					).put(
						"r_orderItemToSeatReservations_commerceOrderItemId",
						orderItemId
					).put(
						"r_productToSeatReservations_CProductId", productId
					).put(
						"seatKey", TheaterRestUtil.getSeatKey(productId, seatNumber)
					).put(
						"seatNumber", seatNumber
					).toString(),
					TheaterRestUtil.toURI("/o/c/seatreservations"));
			}
			catch (Exception exception) {
				_log.error(
					String.format(
						"Unable to hold seat %s for cart line %d, removing the " +
							"line",
						seatNumber, orderItemId),
					exception);

				delete(
					authorization, "",
					TheaterRestUtil.toURI(
						"/o/headless-commerce-admin-order/v1.0/orderItems/" +
							orderItemId));

				break;
			}
		}

		return new ResponseEntity<>(HttpStatus.OK);
	}

	private static final Log _log = LogFactory.getLog(
		SeatReservationActionRestController.class);

	@Autowired
	private LiferayOAuth2AccessTokenManager _liferayOAuth2AccessTokenManager;

}
