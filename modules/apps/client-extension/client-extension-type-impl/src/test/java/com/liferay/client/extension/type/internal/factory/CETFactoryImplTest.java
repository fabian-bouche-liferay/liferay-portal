/**
 * SPDX-FileCopyrightText: (c) 2025 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.client.extension.type.internal.factory;

import com.liferay.client.extension.constants.ClientExtensionEntryConstants;
import com.liferay.client.extension.exception.ClientExtensionEntryTypeSettingsException;
import com.liferay.client.extension.model.ClientExtensionEntry;
import com.liferay.client.extension.type.CommerceProductRendererCET;
import com.liferay.client.extension.type.CommerceProductTypeCET;
import com.liferay.client.extension.type.GlobalCSSCET;
import com.liferay.client.extension.type.factory.CETImplFactory;
import com.liferay.petra.string.StringBundler;
import com.liferay.petra.string.StringPool;
import com.liferay.portal.kernel.test.util.RandomTestUtil;
import com.liferay.portal.kernel.util.UnicodeProperties;
import com.liferay.portal.kernel.util.UnicodePropertiesBuilder;
import com.liferay.portal.test.rule.LiferayUnitTestRule;

import org.junit.Assert;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;

import org.mockito.Mockito;

/**
 * @author Iván Zaera Avellón
 */
public class CETFactoryImplTest {

	@ClassRule
	@Rule
	public static final LiferayUnitTestRule liferayUnitTestRule =
		LiferayUnitTestRule.INSTANCE;

	@Test
	public void testCreate() throws Exception {
		CETFactoryImpl cetFactoryImpl = new CETFactoryImpl();

		cetFactoryImpl.activate();

		ClientExtensionEntry clientExtensionEntry = Mockito.mock(
			ClientExtensionEntry.class);

		Mockito.when(
			clientExtensionEntry.getProperties()
		).thenReturn(
			StringPool.BLANK
		);

		Mockito.when(
			clientExtensionEntry.getType()
		).thenReturn(
			ClientExtensionEntryConstants.TYPE_GLOBAL_CSS
		);

		String url = "http://" + RandomTestUtil.randomString();

		Mockito.when(
			clientExtensionEntry.getTypeSettings()
		).thenReturn(
			"scope=company\nurl=" + url
		);

		GlobalCSSCET globalCSSCET = (GlobalCSSCET)cetFactoryImpl.create(
			clientExtensionEntry, false);

		Assert.assertEquals("company", globalCSSCET.getScope());
		Assert.assertEquals(url, globalCSSCET.getURL());
	}

	@Test
	public void testCreateCommerceProductRenderer() throws Exception {
		CETFactoryImpl cetFactoryImpl = new CETFactoryImpl();

		cetFactoryImpl.activate();

		ClientExtensionEntry clientExtensionEntry = Mockito.mock(
			ClientExtensionEntry.class);

		Mockito.when(
			clientExtensionEntry.getProperties()
		).thenReturn(
			StringPool.BLANK
		);

		Mockito.when(
			clientExtensionEntry.getType()
		).thenReturn(
			ClientExtensionEntryConstants.TYPE_COMMERCE_PRODUCT_RENDERER
		);

		String url = "http://" + RandomTestUtil.randomString() + ".js";

		Mockito.when(
			clientExtensionEntry.getTypeSettings()
		).thenReturn(
			StringBundler.concat(
				"htmlElementName=test-renderer\nincludeDefaultRenderer=true\n",
				"productTypeName=test-type\nurls=", url, "\nuseESM=true")
		);

		CommerceProductRendererCET commerceProductRendererCET =
			(CommerceProductRendererCET)cetFactoryImpl.create(
				clientExtensionEntry, false);

		Assert.assertEquals(
			"test-renderer", commerceProductRendererCET.getHTMLElementName());
		Assert.assertEquals(
			"test-type", commerceProductRendererCET.getProductTypeName());
		Assert.assertEquals(url, commerceProductRendererCET.getURLs());
		Assert.assertTrue(
			commerceProductRendererCET.isIncludeDefaultRenderer());
		Assert.assertTrue(commerceProductRendererCET.isUseESM());
	}

	@Test
	public void testCreateCommerceProductType() throws Exception {
		CETFactoryImpl cetFactoryImpl = new CETFactoryImpl();

		cetFactoryImpl.activate();

		ClientExtensionEntry clientExtensionEntry = Mockito.mock(
			ClientExtensionEntry.class);

		Mockito.when(
			clientExtensionEntry.getProperties()
		).thenReturn(
			StringPool.BLANK
		);

		Mockito.when(
			clientExtensionEntry.getType()
		).thenReturn(
			ClientExtensionEntryConstants.TYPE_COMMERCE_PRODUCT_TYPE
		);

		String url = "http://" + RandomTestUtil.randomString() + ".js";

		Mockito.when(
			clientExtensionEntry.getTypeSettings()
		).thenReturn(
			StringBundler.concat(
				"htmlElementName=test-editor\nproductTypeLabel=Test Type\n",
				"productTypeName=test-type\nurls=", url)
		);

		CommerceProductTypeCET commerceProductTypeCET =
			(CommerceProductTypeCET)cetFactoryImpl.create(
				clientExtensionEntry, false);

		Assert.assertEquals(
			"test-editor", commerceProductTypeCET.getHTMLElementName());
		Assert.assertEquals(
			"Test Type", commerceProductTypeCET.getProductTypeLabel());
		Assert.assertEquals(
			"test-type", commerceProductTypeCET.getProductTypeName());
		Assert.assertEquals(url, commerceProductTypeCET.getURLs());
		Assert.assertFalse(commerceProductTypeCET.isUseESM());
	}

	@Test
	public void testTransformURLsWithAmpersands() {
		CETFactoryImpl cetFactoryImpl = new CETFactoryImpl();

		CETImplFactory<?> cetImplFactory = Mockito.mock(CETImplFactory.class);

		Mockito.when(
			cetImplFactory.isURLCETPropertyName(Mockito.anyString())
		).thenReturn(
			true
		);

		UnicodeProperties unicodeProperties = cetFactoryImpl.transformURLs(
			StringPool.BLANK, cetImplFactory,
			UnicodePropertiesBuilder.put(
				"url", "https://example.com/css2?family=Arial&family=Times"
			).build());

		Assert.assertEquals(
			"https://example.com/css2?family=Arial&family=Times",
			unicodeProperties.get("url"));
	}

	@Test
	public void testTransformURLsWithQuotes() {
		CETFactoryImpl cetFactoryImpl = new CETFactoryImpl();

		CETImplFactory<?> cetImplFactory = Mockito.mock(CETImplFactory.class);

		Mockito.when(
			cetImplFactory.isURLCETPropertyName(Mockito.anyString())
		).thenReturn(
			true
		);

		UnicodeProperties unicodeProperties = cetFactoryImpl.transformURLs(
			StringPool.BLANK, cetImplFactory,
			UnicodePropertiesBuilder.put(
				"url", "http://example.com' onmouseover='alert(1)"
			).build());

		Assert.assertEquals(
			"http://example.com&#39; onmouseover=&#39;alert(1)",
			unicodeProperties.get("url"));

		unicodeProperties = cetFactoryImpl.transformURLs(
			StringPool.BLANK, cetImplFactory,
			UnicodePropertiesBuilder.put(
				"url", "http://example.com\" onmouseover=\"alert(1)"
			).build());

		Assert.assertEquals(
			"http://example.com&#34; onmouseover=&#34;alert(1)",
			unicodeProperties.get("url"));
	}

	@Test
	public void testValidateCommerceProductRenderer() throws Exception {
		_assertInvalid(
			"HTML element name must contain at least one hyphen",
			"htmlElementName=renderer\nproductTypeName=test-type\nurls=" +
				"http://example.com/a.js",
			ClientExtensionEntryConstants.TYPE_COMMERCE_PRODUCT_RENDERER);
		_assertInvalid(
			"Product type name is null",
			"htmlElementName=test-renderer\nurls=http://example.com/a.js",
			ClientExtensionEntryConstants.TYPE_COMMERCE_PRODUCT_RENDERER);
		_assertInvalid(
			"At least one JavaScript URL is required",
			"htmlElementName=test-renderer\nproductTypeName=test-type",
			ClientExtensionEntryConstants.TYPE_COMMERCE_PRODUCT_RENDERER);
	}

	@Test
	public void testValidateCommerceProductType() throws Exception {
		_assertInvalid(
			"Product type name is null",
			"htmlElementName=test-editor\nurls=http://example.com/a.js",
			ClientExtensionEntryConstants.TYPE_COMMERCE_PRODUCT_TYPE);

		CETFactoryImpl cetFactoryImpl = new CETFactoryImpl();

		cetFactoryImpl.activate();

		cetFactoryImpl.validate(
			RandomTestUtil.randomLong(),
			UnicodePropertiesBuilder.load(
				"htmlElementName=test-editor\nproductTypeName=test-type\n" +
					"urls=http://example.com/a.js"
			).build(),
			null, ClientExtensionEntryConstants.TYPE_COMMERCE_PRODUCT_TYPE);
	}

	private void _assertInvalid(
			String message, String typeSettings, String type)
		throws Exception {

		CETFactoryImpl cetFactoryImpl = new CETFactoryImpl();

		cetFactoryImpl.activate();

		try {
			cetFactoryImpl.validate(
				RandomTestUtil.randomLong(),
				UnicodePropertiesBuilder.load(
					typeSettings
				).build(),
				null, type);

			Assert.fail();
		}
		catch (ClientExtensionEntryTypeSettingsException
					clientExtensionEntryTypeSettingsException) {

			Assert.assertEquals(
				message,
				clientExtensionEntryTypeSettingsException.getMessage());
		}
	}

}