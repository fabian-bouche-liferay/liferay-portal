/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.clarity.solution;

import com.liferay.client.extension.util.spring.boot3.BaseRestController;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.web.reactive.function.client.ExchangeFilterFunction;

/**
 * Logs every call the controllers make to Liferay, with the call from
 * Liferay that caused it.
 *
 * @author Fabian Bouché
 */
public abstract class ClarityBaseRestController extends BaseRestController {

	@Override
	protected ExchangeFilterFunction getWebClientExchangeFilterFunction() {
		return (clientRequest, exchangeFunction) -> {
			int call = CallLogUtil.countCall();
			String requestId = CallLogUtil.getRequestId();
			long startTime = System.nanoTime();

			return exchangeFunction.exchange(
				clientRequest
			).doOnNext(
				clientResponse -> {
					if (_log.isInfoEnabled()) {
						_log.info(
							String.format(
								"OUT %s.%d %s %s %d %d ms", requestId, call,
								clientRequest.method(),
								clientRequest.url(
								).getRawPath() +
									((clientRequest.url(
									).getRawQuery() == null) ? "" :
										"?" +
											clientRequest.url(
											).getRawQuery()),
								clientResponse.statusCode(
								).value(),
								(System.nanoTime() - startTime) / 1000000));
					}
				}
			);
		};
	}

	private static final Log _log = LogFactory.getLog(
		ClarityBaseRestController.class);

}
