/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.clarity.solution;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Ties each call this microservice makes to Liferay to the call Liferay made
 * to it, so that the log shows how many round trips one Liferay call costs.
 *
 * @author Fabian Bouché
 */
public class CallLogUtil {

	public static void begin() {
		_calls.set(new AtomicInteger());
		_requestId.set(_counter.incrementAndGet());
	}

	public static int countCall() {
		AtomicInteger calls = _calls.get();

		if (calls == null) {
			return 0;
		}

		return calls.incrementAndGet();
	}

	public static int end() {
		AtomicInteger calls = _calls.get();

		_calls.remove();
		_requestId.remove();

		if (calls == null) {
			return 0;
		}

		return calls.get();
	}

	public static String getRequestId() {
		Long requestId = _requestId.get();

		if (requestId == null) {
			return "-";
		}

		return "#" + requestId;
	}

	private static final ThreadLocal<AtomicInteger> _calls =
		new ThreadLocal<>();
	private static final AtomicLong _counter = new AtomicLong();
	private static final ThreadLocal<Long> _requestId = new ThreadLocal<>();

}
