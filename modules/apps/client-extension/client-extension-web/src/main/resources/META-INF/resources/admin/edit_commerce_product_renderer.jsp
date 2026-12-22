<%--
/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */
--%>

<%@ include file="/admin/init.jsp" %>

<%
EditClientExtensionEntryDisplayContext<CommerceProductRendererCET> editClientExtensionEntryDisplayContext = (EditClientExtensionEntryDisplayContext)renderRequest.getAttribute(ClientExtensionAdminWebKeys.EDIT_CLIENT_EXTENSION_ENTRY_DISPLAY_CONTEXT);

CommerceProductRendererCET commerceProductRendererCET = editClientExtensionEntryDisplayContext.getCET();
%>

<aui:input label="product-type-name" name="productTypeName" required="<%= true %>" type="text" value="<%= commerceProductRendererCET.getProductTypeName() %>" />

<aui:input label="html-element-name" name="htmlElementName" required="<%= true %>" type="text" value="<%= commerceProductRendererCET.getHTMLElementName() %>" />

<aui:input label="js-url" name="urls" required="<%= true %>" type="text" value="<%= commerceProductRendererCET.getURLs() %>" />

<aui:input label="css-url" name="cssURLs" type="text" value="<%= commerceProductRendererCET.getCSSURLs() %>" />

<aui:input label="include-default-renderer" name="includeDefaultRenderer" type="checkbox" value="<%= commerceProductRendererCET.isIncludeDefaultRenderer() %>" />

<aui:input label="use-esm" name="useESM" type="checkbox" value="<%= commerceProductRendererCET.isUseESM() %>" />