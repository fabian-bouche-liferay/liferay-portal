/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.util;

import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.util.HtmlUtil;
import com.liferay.portal.kernel.util.StringUtil;
import com.liferay.portal.kernel.util.Validator;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;

import java.util.Map;

/**
 * @author Fabian Bouché
 */
public class CustomElementUtil {

	public static void render(
			Map<String, String> attributes, String cssURLs,
			String htmlElementName, HttpServletResponse httpServletResponse,
			String urls, boolean useESM)
		throws IOException {

		PrintWriter printWriter = httpServletResponse.getWriter();

		for (String cssURL : StringUtil.split(cssURLs, StringPool.NEW_LINE)) {
			printWriter.print("<link href=\"");
			printWriter.print(HtmlUtil.escapeAttribute(cssURL));
			printWriter.print("\" rel=\"stylesheet\" />");
		}

		for (String url : StringUtil.split(urls, StringPool.NEW_LINE)) {
			printWriter.print("<script src=\"");
			printWriter.print(HtmlUtil.escapeAttribute(url));
			printWriter.print("\" type=\"");
			printWriter.print(useESM ? "module" : "text/javascript");
			printWriter.print("\"></script>");
		}

		printWriter.print(StringPool.LESS_THAN);
		printWriter.print(htmlElementName);

		for (Map.Entry<String, String> entry : attributes.entrySet()) {
			if (Validator.isNull(entry.getValue())) {
				continue;
			}

			printWriter.print(StringPool.SPACE);
			printWriter.print(entry.getKey());
			printWriter.print("=\"");
			printWriter.print(HtmlUtil.escapeAttribute(entry.getValue()));
			printWriter.print(StringPool.QUOTE);
		}

		printWriter.print("></");
		printWriter.print(htmlElementName);
		printWriter.print(StringPool.GREATER_THAN);
	}

}