<%--
/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */
--%>

<%@ include file="/admin/init.jsp" %>

<%
EditClientExtensionEntryDisplayContext<CommerceProductTypeCET> editClientExtensionEntryDisplayContext = (EditClientExtensionEntryDisplayContext)renderRequest.getAttribute(ClientExtensionAdminWebKeys.EDIT_CLIENT_EXTENSION_ENTRY_DISPLAY_CONTEXT);

CommerceProductTypeCET commerceProductTypeCET = editClientExtensionEntryDisplayContext.getCET();
%>

<aui:input label="product-type-name" name="productTypeName" required="<%= true %>" type="text" value="<%= commerceProductTypeCET.getProductTypeName() %>" />

<aui:input label="product-type-label" name="productTypeLabel" required="<%= true %>" type="text" value="<%= commerceProductTypeCET.getProductTypeLabel() %>" />

<aui:input label="html-element-name" name="htmlElementName" required="<%= true %>" type="text" value="<%= commerceProductTypeCET.getHTMLElementName() %>" />

<aui:input label="js-url" name="urls" required="<%= true %>" type="text" value="<%= commerceProductTypeCET.getURLs() %>" />

<aui:input label="css-url" name="cssURLs" type="text" value="<%= commerceProductTypeCET.getCSSURLs() %>" />

<aui:input label="use-esm" name="useESM" type="checkbox" value="<%= commerceProductTypeCET.isUseESM() %>" />