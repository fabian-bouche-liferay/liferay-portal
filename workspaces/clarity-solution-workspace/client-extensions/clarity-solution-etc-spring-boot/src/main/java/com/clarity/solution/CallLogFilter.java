/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.clarity.solution;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Logs every call Liferay makes to this microservice: its path, status,
 * duration and the number of calls it made back to Liferay.
 *
 * @author Fabian Bouché
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CallLogFilter extends OncePerRequestFilter {

	@Override
	protected void doFilterInternal(
			HttpServletRequest httpServletRequest,
			HttpServletResponse httpServletResponse, FilterChain filterChain)
		throws IOException, ServletException {

		CallLogUtil.begin();

		String requestId = CallLogUtil.getRequestId();
		long startTime = System.nanoTime();

		try {
			filterChain.doFilter(httpServletRequest, httpServletResponse);
		}
		finally {
			int calls = CallLogUtil.end();

			if (_log.isInfoEnabled()) {
				_log.info(
					String.format(
						"IN %s %s %s %d %d ms, %d calls to Liferay", requestId,
						httpServletRequest.getMethod(),
						httpServletRequest.getRequestURI(),
						httpServletResponse.getStatus(),
						(System.nanoTime() - startTime) / 1000000, calls));
			}
		}
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest httpServletRequest) {
		return "/ready".equals(httpServletRequest.getRequestURI());
	}

	private static final Log _log = LogFactory.getLog(CallLogFilter.class);

}
