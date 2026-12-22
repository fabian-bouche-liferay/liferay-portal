/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.data.source;

import com.liferay.account.constants.AccountConstants;
import com.liferay.account.model.AccountEntry;
import com.liferay.commerce.client.extension.web.internal.configuration.FunctionCPDataSourceConfiguration;
import com.liferay.commerce.client.extension.web.internal.util.FunctionUtil;
import com.liferay.commerce.constants.CommerceWebKeys;
import com.liferay.commerce.context.CommerceContext;
import com.liferay.commerce.product.catalog.CPCatalogEntry;
import com.liferay.commerce.product.data.source.CPDataSource;
import com.liferay.commerce.product.data.source.CPDataSourceResult;
import com.liferay.commerce.product.helper.CPDefinitionHelper;
import com.liferay.commerce.product.model.CProduct;
import com.liferay.commerce.product.permission.CommerceProductViewPermission;
import com.liferay.commerce.product.service.CProductLocalService;
import com.liferay.osgi.util.configuration.ConfigurationFactoryUtil;
import com.liferay.portal.catapult.PortalCatapult;
import com.liferay.portal.configuration.metatype.bnd.util.ConfigurableUtil;
import com.liferay.portal.kernel.json.JSONArray;
import com.liferay.portal.kernel.json.JSONFactory;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.security.permission.PermissionChecker;
import com.liferay.portal.kernel.service.CompanyLocalService;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.GetterUtil;
import com.liferay.portal.kernel.util.HashMapDictionaryBuilder;
import com.liferay.portal.kernel.util.WebKeys;

import jakarta.servlet.http.HttpServletRequest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceRegistration;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.ConfigurationPolicy;
import org.osgi.service.component.annotations.Deactivate;
import org.osgi.service.component.annotations.Reference;

/**
 * Lets a microservice client extension choose the products of a product
 * publisher that uses it as its data source.
 *
 * <p>
 * The microservice receives the page's context (<code>accountId</code>,
 * <code>channelId</code>, <code>groupId</code>, <code>languageId</code>) and
 * the requested range (<code>start</code>, <code>end</code>), and answers with
 * the product IDs of that range in <code>items</code> and the size of the whole
 * list in <code>totalCount</code>. Products the buyer cannot see are left out.
 * </p>
 *
 * @author Fabian Bouché
 */
@Component(
	configurationPid = "com.liferay.commerce.client.extension.web.internal.configuration.FunctionCPDataSourceConfiguration",
	configurationPolicy = ConfigurationPolicy.REQUIRE, service = {}
)
public class FunctionCPDataSource implements CPDataSource {

	@Override
	public String getLabel(Locale locale) {
		return _label;
	}

	@Override
	public String getName() {
		return _name;
	}

	@Override
	public CPDataSourceResult getResult(
			HttpServletRequest httpServletRequest, int start, int end)
		throws Exception {

		ThemeDisplay themeDisplay =
			(ThemeDisplay)httpServletRequest.getAttribute(
				WebKeys.THEME_DISPLAY);

		if ((_companyId != 0) && (_companyId != themeDisplay.getCompanyId())) {
			return new CPDataSourceResult(Collections.emptyList(), 0);
		}

		long accountEntryId = AccountConstants.ACCOUNT_ENTRY_ID_GUEST;
		long commerceChannelGroupId = themeDisplay.getScopeGroupId();
		long commerceChannelId = 0;

		CommerceContext commerceContext =
			(CommerceContext)httpServletRequest.getAttribute(
				CommerceWebKeys.COMMERCE_CONTEXT);

		if (commerceContext != null) {
			AccountEntry accountEntry = commerceContext.getAccountEntry();

			if (accountEntry != null) {
				accountEntryId = accountEntry.getAccountEntryId();
			}

			commerceChannelGroupId =
				commerceContext.getCommerceChannelGroupId();
			commerceChannelId = commerceContext.getCommerceChannelId();
		}

		JSONObject jsonObject = FunctionUtil.launch(
			_functionCPDataSourceConfiguration.cacheTimeToLive(),
			themeDisplay.getCompanyId(), _jsonFactory,
			_functionCPDataSourceConfiguration.
				oAuth2ApplicationExternalReferenceCode(),
			"commerceProductDataSource " + _name,
			JSONUtil.put(
				"accountId", accountEntryId
			).put(
				"channelId", commerceChannelId
			).put(
				"end", end
			).put(
				"groupId", themeDisplay.getScopeGroupId()
			).put(
				"languageId", themeDisplay.getLanguageId()
			).put(
				"start", start
			),
			_portalCatapult, _functionCPDataSourceConfiguration.resourcePath(),
			_userLocalService);

		List<CPCatalogEntry> cpCatalogEntries = new ArrayList<>();

		JSONArray jsonArray = jsonObject.getJSONArray("items");

		PermissionChecker permissionChecker =
			themeDisplay.getPermissionChecker();

		for (int i = 0; (jsonArray != null) && (i < jsonArray.length()); i++) {
			CProduct cProduct = _cProductLocalService.fetchCProduct(
				GetterUtil.getLong(jsonArray.get(i)));

			if ((cProduct == null) ||
				(cProduct.getPublishedCPDefinitionId() == 0) ||
				!_commerceProductViewPermission.contains(
					permissionChecker, accountEntryId, commerceChannelGroupId,
					cProduct.getPublishedCPDefinitionId())) {

				continue;
			}

			CPCatalogEntry cpCatalogEntry =
				_cpDefinitionHelper.getCPCatalogEntry(
					accountEntryId, commerceChannelGroupId,
					cProduct.getPublishedCPDefinitionId(),
					themeDisplay.getLocale());

			if (cpCatalogEntry == null) {
				continue;
			}

			cpCatalogEntries.add(cpCatalogEntry);
		}

		return new CPDataSourceResult(
			cpCatalogEntries,
			jsonObject.getInt("totalCount", cpCatalogEntries.size()));
	}

	@Activate
	protected void activate(
			BundleContext bundleContext, Map<String, Object> properties)
		throws Exception {

		_companyId = ConfigurationFactoryUtil.getCompanyId(
			_companyLocalService, properties);
		_functionCPDataSourceConfiguration =
			ConfigurableUtil.createConfigurable(
				FunctionCPDataSourceConfiguration.class, properties);
		_label = GetterUtil.getString(properties.get("name"));

		_name =
			"function#" +
				ConfigurationFactoryUtil.getExternalReferenceCode(properties);

		_serviceRegistration = bundleContext.registerService(
			CPDataSource.class, this,
			HashMapDictionaryBuilder.<String, Object>put(
				"commerce.product.data.source.name", _name
			).build());
	}

	@Deactivate
	protected void deactivate() {
		if (_serviceRegistration != null) {
			_serviceRegistration.unregister();

			_serviceRegistration = null;
		}
	}

	@Reference
	private CProductLocalService _cProductLocalService;

	@Reference
	private CommerceProductViewPermission _commerceProductViewPermission;

	private long _companyId;

	@Reference
	private CompanyLocalService _companyLocalService;

	@Reference
	private CPDefinitionHelper _cpDefinitionHelper;

	private volatile FunctionCPDataSourceConfiguration
		_functionCPDataSourceConfiguration;

	@Reference
	private JSONFactory _jsonFactory;

	private String _label;
	private String _name;

	@Reference
	private PortalCatapult _portalCatapult;

	private ServiceRegistration<CPDataSource> _serviceRegistration;

	@Reference
	private UserLocalService _userLocalService;

}