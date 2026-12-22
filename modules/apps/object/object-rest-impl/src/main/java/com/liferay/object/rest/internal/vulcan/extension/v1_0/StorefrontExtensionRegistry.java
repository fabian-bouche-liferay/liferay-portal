/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.object.rest.internal.vulcan.extension.v1_0;

import com.liferay.osgi.service.tracker.collections.map.ServiceTrackerMap;
import com.liferay.osgi.service.tracker.collections.map.ServiceTrackerMapFactory;
import com.liferay.portal.kernel.util.GetterUtil;
import com.liferay.portal.vulcan.dto.converter.DTOConverter;

import org.osgi.framework.BundleContext;
import org.osgi.framework.ServiceReference;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Deactivate;
import org.osgi.util.tracker.ServiceTrackerCustomizer;

/**
 * @author Fabian Bouché
 */
@Component(service = StorefrontExtensionRegistry.class)
public class StorefrontExtensionRegistry {

	public boolean isReadOnly(String externalDTOClassName) {
		return GetterUtil.getBoolean(
			_serviceTrackerMap.getService(externalDTOClassName));
	}

	public boolean isStorefront(String externalDTOClassName) {
		if (externalDTOClassName == null) {
			return false;
		}

		return _serviceTrackerMap.containsKey(externalDTOClassName);
	}

	@Activate
	protected void activate(BundleContext bundleContext) {
		_serviceTrackerMap = ServiceTrackerMapFactory.openSingleValueMap(
			bundleContext, DTOConverter.class,
			"(&(extension.audience=storefront)(external.dto.class.name=*))",
			(serviceReference, emitter) -> emitter.emit(
				(String)serviceReference.getProperty(
					"external.dto.class.name")),
			new ServiceTrackerCustomizer<DTOConverter<?, ?>, Boolean>() {

				@Override
				public Boolean addingService(
					ServiceReference<DTOConverter<?, ?>> serviceReference) {

					return GetterUtil.getBoolean(
						serviceReference.getProperty("extension.read.only"));
				}

				@Override
				public void modifiedService(
					ServiceReference<DTOConverter<?, ?>> serviceReference,
					Boolean readOnly) {
				}

				@Override
				public void removedService(
					ServiceReference<DTOConverter<?, ?>> serviceReference,
					Boolean readOnly) {
				}

			});
	}

	@Deactivate
	protected void deactivate() {
		_serviceTrackerMap.close();
	}

	private ServiceTrackerMap<String, Boolean> _serviceTrackerMap;

}