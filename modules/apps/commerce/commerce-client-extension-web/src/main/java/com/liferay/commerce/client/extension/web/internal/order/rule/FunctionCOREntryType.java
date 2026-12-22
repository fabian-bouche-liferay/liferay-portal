/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.commerce.client.extension.web.internal.order.rule;

import com.liferay.commerce.client.extension.web.internal.configuration.FunctionCOREntryTypeConfiguration;
import com.liferay.commerce.client.extension.web.internal.util.FunctionUtil;
import com.liferay.commerce.model.CommerceOrder;
import com.liferay.commerce.order.rule.entry.type.COREntryType;
import com.liferay.commerce.order.rule.entry.type.COREntryTypeItem;
import com.liferay.commerce.order.rule.entry.type.COREntryTypeJSPContributor;
import com.liferay.commerce.order.rule.model.COREntry;
import com.liferay.commerce.order.rule.service.COREntryLocalService;
import com.liferay.commerce.product.service.CommerceChannelLocalService;
import com.liferay.osgi.util.configuration.ConfigurationFactoryUtil;
import com.liferay.petra.string.CharPool;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.catapult.PortalCatapult;
import com.liferay.portal.configuration.metatype.bnd.util.ConfigurableUtil;
import com.liferay.portal.kernel.exception.PortalException;
import com.liferay.portal.kernel.json.JSONFactory;
import com.liferay.portal.kernel.json.JSONObject;
import com.liferay.portal.kernel.json.JSONUtil;
import com.liferay.portal.kernel.language.Language;
import com.liferay.portal.kernel.log.Log;
import com.liferay.portal.kernel.log.LogFactoryUtil;
import com.liferay.portal.kernel.service.CompanyLocalService;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.theme.PortletDisplay;
import com.liferay.portal.kernel.theme.ThemeDisplay;
import com.liferay.portal.kernel.util.ArrayUtil;
import com.liferay.portal.kernel.util.GetterUtil;
import com.liferay.portal.kernel.util.HashMapDictionaryBuilder;
import com.liferay.portal.kernel.util.HtmlUtil;
import com.liferay.portal.kernel.util.LocaleUtil;
import com.liferay.portal.kernel.util.StringUtil;
import com.liferay.portal.kernel.util.UnicodeProperties;
import com.liferay.portal.kernel.util.UnicodePropertiesBuilder;
import com.liferay.portal.kernel.util.WebKeys;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.PrintWriter;

import java.util.ArrayList;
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
 * Lets a microservice client extension decide whether an order meets an order
 * rule.
 *
 * <p>
 * The rule's settings are the free values named by
 * <code>settingNames</code>, which the order rule's edit screen shows as text
 * fields. The microservice receives the order, its items, the rule and its
 * settings, and answers <code>{"valid": boolean, "message": string}</code>.
 * An order that cannot be evaluated is refused.
 * </p>
 *
 * @author Fabian Bouché
 */
@Component(
	configurationPid = "com.liferay.commerce.client.extension.web.internal.configuration.FunctionCOREntryTypeConfiguration",
	configurationPolicy = ConfigurationPolicy.REQUIRE, service = {}
)
public class FunctionCOREntryType
	implements COREntryType, COREntryTypeJSPContributor {

	@Override
	public boolean evaluate(COREntry corEntry, CommerceOrder commerceOrder)
		throws PortalException {

		JSONObject jsonObject = _evaluate(
			corEntry, commerceOrder, LocaleUtil.getMostRelevantLocale(),
			"evaluate");

		return jsonObject.getBoolean("valid");
	}

	@Override
	public boolean evaluate(
		COREntry corEntry, List<COREntryTypeItem> corEntryTypeItems) {

		throw new UnsupportedOperationException();
	}

	@Override
	public String getErrorMessage(
			COREntry corEntry, CommerceOrder commerceOrder, Locale locale)
		throws PortalException {

		JSONObject jsonObject = _evaluate(
			corEntry, commerceOrder, locale, "getErrorMessage");

		return jsonObject.getString(
			"message", _language.get(locale, "an-unexpected-error-occurred"));
	}

	@Override
	public String getKey() {
		return _key;
	}

	@Override
	public String getLabel(Locale locale) {
		return _label;
	}

	@Override
	public boolean isActive() {
		return true;
	}

	@Override
	public void render(
			long corEntryId, HttpServletRequest httpServletRequest,
			HttpServletResponse httpServletResponse)
		throws Exception {

		String[] settingNames =
			_functionCOREntryTypeConfiguration.settingNames();

		if (ArrayUtil.isEmpty(settingNames)) {
			return;
		}

		ThemeDisplay themeDisplay =
			(ThemeDisplay)httpServletRequest.getAttribute(
				WebKeys.THEME_DISPLAY);

		PortletDisplay portletDisplay = themeDisplay.getPortletDisplay();

		String namespace = portletDisplay.getNamespace();

		UnicodeProperties typeSettingsUnicodeProperties =
			_getTypeSettingsUnicodeProperties(
				_corEntryLocalService.fetchCOREntry(corEntryId));

		StringBundler sb = new StringBundler();

		sb.append("<div class=\"panel panel-secondary\"><div class=\"");
		sb.append("panel-header\"><span class=\"panel-title\">");
		sb.append(
			HtmlUtil.escape(
				_language.get(themeDisplay.getLocale(), "configuration")));
		sb.append("</span></div><div class=\"panel-body\">");

		for (String settingName : settingNames) {
			String id = StringBundler.concat(
				namespace, "type--settings--", settingName, "--");

			sb.append("<div class=\"form-group\"><label for=\"");
			sb.append(HtmlUtil.escapeAttribute(id));
			sb.append("\">");
			sb.append(
				HtmlUtil.escape(
					_getSettingLabel(themeDisplay.getLocale(), settingName)));
			sb.append("</label><input class=\"form-control\" id=\"");
			sb.append(HtmlUtil.escapeAttribute(id));
			sb.append("\" name=\"");
			sb.append(HtmlUtil.escapeAttribute(id));
			sb.append("\" type=\"text\" value=\"");
			sb.append(
				HtmlUtil.escapeAttribute(
					typeSettingsUnicodeProperties.getProperty(
						settingName, StringPool.BLANK)));
			sb.append("\" /></div>");
		}

		sb.append("</div></div>");

		PrintWriter printWriter = httpServletResponse.getWriter();

		printWriter.write(sb.toString());
	}

	@Activate
	protected void activate(
			BundleContext bundleContext, Map<String, Object> properties)
		throws Exception {

		_companyId = ConfigurationFactoryUtil.getCompanyId(
			_companyLocalService, properties);
		_functionCOREntryTypeConfiguration =
			ConfigurableUtil.createConfigurable(
				FunctionCOREntryTypeConfiguration.class, properties);
		_key =
			"function#" +
				ConfigurationFactoryUtil.getExternalReferenceCode(properties);
		_label = GetterUtil.getString(properties.get("name"));

		_serviceRegistrations.add(
			bundleContext.registerService(
				COREntryType.class, this,
				HashMapDictionaryBuilder.<String, Object>put(
					"commerce.order.rule.entry.type.key", _key
				).put(
					"commerce.order.rule.entry.type.order",
					_functionCOREntryTypeConfiguration.order()
				).build()));
		_serviceRegistrations.add(
			bundleContext.registerService(
				COREntryTypeJSPContributor.class, this,
				HashMapDictionaryBuilder.<String, Object>put(
					"commerce.order.rule.entry.type.jsp.contributor.key", _key
				).build()));
	}

	@Deactivate
	protected void deactivate() {
		for (ServiceRegistration<?> serviceRegistration :
				_serviceRegistrations) {

			serviceRegistration.unregister();
		}

		_serviceRegistrations.clear();
	}

	private JSONObject _evaluate(
		COREntry corEntry, CommerceOrder commerceOrder, Locale locale,
		String operation) {

		if ((_companyId != 0) && (_companyId != commerceOrder.getCompanyId())) {
			return JSONUtil.put("valid", true);
		}

		try {
			JSONObject settingsJSONObject = _jsonFactory.createJSONObject();

			UnicodeProperties typeSettingsUnicodeProperties =
				_getTypeSettingsUnicodeProperties(corEntry);

			for (Map.Entry<String, String> entry :
					typeSettingsUnicodeProperties.entrySet()) {

				settingsJSONObject.put(entry.getKey(), entry.getValue());
			}

			return FunctionUtil.launch(
				_functionCOREntryTypeConfiguration.cacheTimeToLive(),
				commerceOrder.getCompanyId(), _jsonFactory,
				_functionCOREntryTypeConfiguration.
					oAuth2ApplicationExternalReferenceCode(),
				StringBundler.concat(
					"commerceOrderRule ", _key, " ", operation),
				JSONUtil.put(
					"languageId", LocaleUtil.toLanguageId(locale)
				).put(
					"order",
					FunctionUtil.getOrderJSONObject(
						_commerceChannelLocalService, commerceOrder)
				).put(
					"orderItems",
					FunctionUtil.getOrderItemsJSONArray(
						commerceOrder, _jsonFactory,
						_functionCOREntryTypeConfiguration.nestedFields())
				).put(
					"rule",
					JSONUtil.put(
						"externalReferenceCode",
						corEntry.getExternalReferenceCode()
					).put(
						"id", corEntry.getCOREntryId()
					).put(
						"name", corEntry.getName()
					)
				).put(
					"settings", settingsJSONObject
				),
				_portalCatapult,
				_functionCOREntryTypeConfiguration.resourcePath(),
				_userLocalService);
		}
		catch (Exception exception) {
			_log.error(exception);

			return JSONUtil.put(
				"message", _language.get(locale, "an-unexpected-error-occurred")
			).put(
				"valid", false
			);
		}
	}

	private String _getSettingLabel(Locale locale, String settingName) {
		String label = _language.get(locale, settingName);

		if (!label.equals(settingName)) {
			return label;
		}

		return StringUtil.upperCaseFirstLetter(
			StringUtil.replace(settingName, CharPool.DASH, CharPool.SPACE));
	}

	private UnicodeProperties _getTypeSettingsUnicodeProperties(
		COREntry corEntry) {

		if (corEntry == null) {
			return new UnicodeProperties(true);
		}

		return UnicodePropertiesBuilder.fastLoad(
			corEntry.getTypeSettings()
		).build();
	}

	private static final Log _log = LogFactoryUtil.getLog(
		FunctionCOREntryType.class);

	@Reference
	private CommerceChannelLocalService _commerceChannelLocalService;

	private long _companyId;

	@Reference
	private CompanyLocalService _companyLocalService;

	@Reference
	private COREntryLocalService _corEntryLocalService;

	private volatile FunctionCOREntryTypeConfiguration
		_functionCOREntryTypeConfiguration;

	@Reference
	private JSONFactory _jsonFactory;

	private String _key;
	private String _label;

	@Reference
	private Language _language;

	@Reference
	private PortalCatapult _portalCatapult;

	private final List<ServiceRegistration<?>> _serviceRegistrations =
		new ArrayList<>();

	@Reference
	private UserLocalService _userLocalService;

}