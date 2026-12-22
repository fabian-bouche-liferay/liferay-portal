/**
 * SPDX-FileCopyrightText: (c) 2000 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.liferay.object.rest.internal.vulcan.extension.v1_0;

import com.liferay.object.constants.ObjectFieldConstants;
import com.liferay.object.constants.ObjectFieldSettingConstants;
import com.liferay.object.constants.ObjectRelationshipConstants;
import com.liferay.object.entry.util.ObjectEntryThreadLocal;
import com.liferay.object.field.setting.util.ObjectFieldSettingUtil;
import com.liferay.object.model.ObjectDefinition;
import com.liferay.object.model.ObjectField;
import com.liferay.object.model.ObjectRelationship;
import com.liferay.object.relationship.util.ObjectRelationshipUtil;
import com.liferay.object.rest.dto.v1_0.ObjectEntry;
import com.liferay.object.rest.internal.util.ObjectDefinitionUtil;
import com.liferay.object.rest.internal.util.ServiceContextUtil;
import com.liferay.object.rest.manager.v1_0.DefaultObjectEntryManager;
import com.liferay.object.rest.manager.v1_0.DefaultObjectEntryManagerProvider;
import com.liferay.object.rest.manager.v1_0.ObjectEntryManager;
import com.liferay.object.rest.manager.v1_0.ObjectEntryManagerRegistry;
import com.liferay.object.rest.manager.v1_0.ObjectRelationshipElementsParser;
import com.liferay.object.rest.manager.v1_0.ObjectRelationshipElementsParserRegistry;
import com.liferay.object.scope.ObjectScopeProvider;
import com.liferay.object.scope.ObjectScopeProviderRegistry;
import com.liferay.object.service.ObjectEntryLocalService;
import com.liferay.object.service.ObjectFieldLocalService;
import com.liferay.object.service.ObjectRelationshipLocalService;
import com.liferay.object.service.ObjectRelationshipService;
import com.liferay.portal.kernel.dao.orm.QueryUtil;
import com.liferay.portal.kernel.model.User;
import com.liferay.portal.kernel.service.GroupLocalService;
import com.liferay.portal.kernel.service.ServiceContext;
import com.liferay.portal.kernel.service.UserLocalService;
import com.liferay.portal.kernel.util.GetterUtil;
import com.liferay.portal.kernel.util.HashMapBuilder;
import com.liferay.portal.kernel.util.LocaleUtil;
import com.liferay.portal.kernel.util.StringUtil;
import com.liferay.portal.kernel.util.Validator;
import com.liferay.portal.vulcan.dto.converter.DTOConverterContext;
import com.liferay.portal.vulcan.dto.converter.DTOConverterRegistry;
import com.liferay.portal.vulcan.dto.converter.DefaultDTOConverterContext;
import com.liferay.portal.vulcan.extension.ExtensionProvider;
import com.liferay.portal.vulcan.extension.PropertyDefinition;
import com.liferay.portal.vulcan.extension.validation.DefaultPropertyValidator;
import com.liferay.portal.vulcan.fields.NestedFieldsSupplier;
import com.liferay.portal.vulcan.pagination.Page;
import com.liferay.portal.vulcan.pagination.Pagination;
import com.liferay.portal.vulcan.util.GroupUtil;

import jakarta.ws.rs.core.UriInfo;

import java.io.Serializable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * @author Carlos Correa
 */
@Component(service = ExtensionProvider.class)
public class ObjectRelationshipExtensionProvider
	extends BaseObjectExtensionProvider {

	@Override
	public Map<String, Serializable> getExtendedProperties(
			long companyId, long userId, String className, Object entity)
		throws Exception {

		ObjectDefinition objectDefinition = fetchObjectDefinition(
			companyId, className);

		if (storefrontExtensionRegistry.isStorefront(className)) {
			return NestedFieldsSupplier.supply(
				nestedFieldName -> _getStorefrontRelatedObjectEntries(
					entity, objectDefinition, nestedFieldName));
		}

		return NestedFieldsSupplier.supply(
			nestedFieldName -> {
				ObjectRelationship objectRelationship =
					_objectRelationshipLocalService.
						fetchObjectRelationshipByObjectDefinitionId(
							objectDefinition.getObjectDefinitionId(),
							nestedFieldName);

				if ((objectRelationship == null) ||
					!objectRelationship.isAllowedObjectRelationshipType(
						objectRelationship.getType())) {

					return null;
				}

				ObjectDefinition relatedObjectDefinition =
					ObjectRelationshipUtil.getRelatedObjectDefinition(
						objectDefinition, objectRelationship);

				if (!relatedObjectDefinition.isActive() ||
					relatedObjectDefinition.isUnmodifiableSystemObject()) {

					return null;
				}

				long primaryKey = getPrimaryKey(entity, objectDefinition);

				if (objectRelationship.hasRelationshipObjectField() &&
					(objectRelationship.getObjectDefinitionId1() ==
						relatedObjectDefinition.getObjectDefinitionId()) &&
					(objectRelationship.getObjectDefinitionId2() ==
						objectDefinition.getObjectDefinitionId())) {

					DefaultObjectEntryManager defaultObjectEntryManager =
						DefaultObjectEntryManagerProvider.provide(
							_objectEntryManagerRegistry.getObjectEntryManager(
								objectDefinition.getCompanyId(),
								objectDefinition.getStorageType()));

					return defaultObjectEntryManager.fetchRelatedObjectEntry(
						_getDefaultDTOConverterContext(
							objectDefinition, primaryKey, null, userId),
						objectDefinition, primaryKey,
						objectRelationship.getName());
				}

				DefaultObjectEntryManager defaultObjectEntryManager =
					DefaultObjectEntryManagerProvider.provide(
						_objectEntryManagerRegistry.getObjectEntryManager(
							objectDefinition.getCompanyId(),
							objectDefinition.getStorageType()));

				Page<ObjectEntry> relatedObjectEntriesPage =
					defaultObjectEntryManager.getRelatedObjectEntries(
						_getDefaultDTOConverterContext(
							objectDefinition, primaryKey, null, userId),
						primaryKey,
						_objectRelationshipLocalService.getObjectRelationship(
							objectDefinition.getObjectDefinitionId(),
							objectRelationship.getName()),
						Pagination.of(QueryUtil.ALL_POS, QueryUtil.ALL_POS));

				if (Objects.equals(
						objectRelationship.getType(),
						ObjectRelationshipConstants.TYPE_ONE_TO_ONE)) {

					List<ObjectEntry> objectEntries =
						(List<ObjectEntry>)relatedObjectEntriesPage.getItems();

					if (objectEntries.isEmpty()) {
						return null;
					}

					return objectEntries.get(0);
				}

				return (Serializable)relatedObjectEntriesPage.getItems();
			});
	}

	@Override
	public Map<String, PropertyDefinition> getExtendedPropertyDefinitions(
			long companyId, String className)
		throws Exception {

		Map<String, PropertyDefinition> extendedPropertyDefinitions =
			new HashMap<>();

		ObjectDefinition objectDefinition = fetchObjectDefinition(
			companyId, className);

		boolean storefront = storefrontExtensionRegistry.isStorefront(
			className);

		for (ObjectRelationship objectRelationship :
				_objectRelationshipLocalService.getAllObjectRelationships(
					objectDefinition.getObjectDefinitionId())) {

			if (!objectRelationship.isAllowedObjectRelationshipType(
					objectRelationship.getType()) ||
				(storefront &&
				 !_isStorefrontObjectRelationship(
					 objectDefinition, objectRelationship))) {

				continue;
			}

			ObjectDefinition relatedObjectDefinition =
				ObjectRelationshipUtil.getRelatedObjectDefinition(
					objectDefinition, objectRelationship);

			if (!relatedObjectDefinition.isActive() ||
				relatedObjectDefinition.isUnmodifiableSystemObject()) {

				continue;
			}

			extendedPropertyDefinitions.put(
				objectRelationship.getName(),
				new PropertyDefinition(
					Collections.singleton(ObjectEntry.class), null,
					StringUtil.removeFirst(
						relatedObjectDefinition.getName(), "C_"),
					ObjectDefinitionUtil.getDescription(
						objectDefinition, objectRelationship),
					objectRelationship.getName(),
					_getPropertyType(objectDefinition, objectRelationship),
					new DefaultPropertyValidator(), false));
		}

		return extendedPropertyDefinitions;
	}

	@Override
	public void setExtendedProperties(
			long companyId, long userId, String className, Object entity,
			Map<String, Serializable> extendedProperties)
		throws Exception {

		setExtendedProperties(
			companyId, userId, className, entity, extendedProperties, false);
	}

	@Override
	public void setExtendedProperties(
			long companyId, long userId, String className, Object entity,
			Map<String, Serializable> extendedProperties, boolean partialUpdate)
		throws Exception {

		if (storefrontExtensionRegistry.isStorefront(className)) {
			return;
		}

		ObjectDefinition objectDefinition = fetchObjectDefinition(
			companyId, className);

		if (objectDefinition == null) {
			throw new IllegalStateException(
				"No object definition exists with class name " + className);
		}

		long primaryKey = getPrimaryKey(entity, objectDefinition);

		for (Map.Entry<String, Serializable> entry :
				extendedProperties.entrySet()) {

			ObjectRelationship objectRelationship =
				_objectRelationshipLocalService.
					getObjectRelationshipByObjectDefinitionId(
						objectDefinition.getObjectDefinitionId(),
						entry.getKey());

			ObjectDefinition relatedObjectDefinition =
				ObjectRelationshipUtil.getRelatedObjectDefinition(
					objectDefinition, objectRelationship);

			ObjectRelationshipElementsParser objectRelationshipElementsParser =
				_objectRelationshipElementsParserRegistry.
					getObjectRelationshipElementsParser(
						relatedObjectDefinition.getClassName(),
						relatedObjectDefinition.getCompanyId(),
						objectRelationship.getType());

			List<ObjectEntry> nestedObjectEntries =
				objectRelationshipElementsParser.parse(
					objectRelationship, entry.getValue());

			DefaultObjectEntryManager defaultObjectEntryManager =
				DefaultObjectEntryManagerProvider.provide(
					_objectEntryManagerRegistry.getObjectEntryManager(
						objectDefinition.getCompanyId(),
						objectDefinition.getStorageType()));

			defaultObjectEntryManager.disassociateRelatedModels(
				_getDefaultDTOConverterContext(
					objectDefinition, primaryKey, null, userId),
				objectDefinition, objectRelationship, primaryKey,
				relatedObjectDefinition, userId);

			for (ObjectEntry nestedObjectEntry : nestedObjectEntries) {
				nestedObjectEntry = _updateObjectEntry(
					objectDefinition.getCompanyId(),
					_getDefaultDTOConverterContext(
						objectDefinition, primaryKey, null, userId),
					relatedObjectDefinition, nestedObjectEntry, partialUpdate);

				_relateNestedObjectEntry(
					objectDefinition, objectRelationship, primaryKey,
					nestedObjectEntry.getId(),
					ServiceContextUtil.createServiceContext(
						objectDefinition.getCompanyId(),
						relatedObjectDefinition.isEnableCategorization(),
						_getGroupId(
							objectDefinition, nestedObjectEntry.getScopeKey()),
						nestedObjectEntry, userId));
			}

			NestedFieldsSupplier.addNestedField(entry.getKey());
		}
	}

	private DefaultDTOConverterContext _getDefaultDTOConverterContext(
			ObjectDefinition objectDefinition, Long objectEntryId,
			UriInfo uriInfo, Long userId)
		throws Exception {

		User user = null;

		if (Validator.isNotNull(userId)) {
			user = _userLocalService.getUser(userId);
		}

		DefaultDTOConverterContext defaultDTOConverterContext =
			new DefaultDTOConverterContext(
				false, null, _dtoConverterRegistry, objectEntryId,
				LocaleUtil.fromLanguageId(
					objectDefinition.getDefaultLanguageId(), true, false),
				uriInfo, user);

		defaultDTOConverterContext.setAttribute("addActions", Boolean.FALSE);

		return defaultDTOConverterContext;
	}

	private long _getGroupId(
		ObjectDefinition objectDefinition, String scopeKey) {

		ObjectScopeProvider objectScopeProvider =
			_objectScopeProviderRegistry.getObjectScopeProvider(
				objectDefinition.getScope());

		if (!objectScopeProvider.isGroupAware()) {
			return 0;
		}

		return GetterUtil.getLong(
			GroupUtil.getGroupId(
				objectDefinition.getCompanyId(), scopeKey, _groupLocalService));
	}

	private PropertyDefinition.PropertyType _getPropertyType(
		ObjectDefinition objectDefinition,
		ObjectRelationship objectRelationship) {

		if ((Objects.equals(
				objectRelationship.getType(),
				ObjectRelationshipConstants.TYPE_ONE_TO_MANY) &&
			 (objectDefinition.getObjectDefinitionId() ==
				 objectRelationship.getObjectDefinitionId2())) ||
			Objects.equals(
				objectRelationship.getType(),
				ObjectRelationshipConstants.TYPE_ONE_TO_ONE)) {

			return PropertyDefinition.PropertyType.SINGLE_ELEMENT;
		}

		return PropertyDefinition.PropertyType.MULTIPLE_ELEMENT;
	}

	private Serializable _getStorefrontRelatedObjectEntries(
			Object entity, ObjectDefinition objectDefinition,
			String objectRelationshipName)
		throws Exception {

		ObjectRelationship objectRelationship =
			_objectRelationshipLocalService.
				fetchObjectRelationshipByObjectDefinitionId(
					objectDefinition.getObjectDefinitionId(),
					objectRelationshipName);

		if ((objectRelationship == null) ||
			!_isStorefrontObjectRelationship(
				objectDefinition, objectRelationship)) {

			return null;
		}

		Set<String> objectFieldNames = new HashSet<>();

		for (ObjectField objectField :
				_objectFieldLocalService.getObjectFields(
					objectRelationship.getObjectDefinitionId2())) {

			// A relationship field of the child points to a parent that the
			// buyer may not see, such as another buyer's cart line

			String storefrontVisibility = ObjectFieldSettingUtil.getValue(
				ObjectFieldSettingConstants.NAME_STOREFRONT_VISIBILITY,
				objectField);

			if (objectField.compareBusinessType(
					ObjectFieldConstants.BUSINESS_TYPE_RELATIONSHIP) ||
				(storefrontVisibility == null)) {

				continue;
			}

			objectFieldNames.add(objectField.getName());
		}

		// The storefront DTO converter only returns entities that the buyer
		// can see in the current channel and account, so related object
		// entries are read through their parent, without their own
		// permissions

		List<com.liferay.object.model.ObjectEntry> objectEntries = null;

		boolean skipObjectEntryResourcePermission =
			ObjectEntryThreadLocal.isSkipObjectEntryResourcePermission();

		try {
			ObjectEntryThreadLocal.setSkipObjectEntryResourcePermission(true);

			objectEntries = _objectEntryLocalService.getRelatedObjectEntries(
				0, objectRelationship.getObjectRelationshipId(), null, true,
				getPrimaryKey(entity, objectDefinition), true, null,
				QueryUtil.ALL_POS, QueryUtil.ALL_POS, null);
		}
		finally {
			ObjectEntryThreadLocal.setSkipObjectEntryResourcePermission(
				skipObjectEntryResourcePermission);
		}

		ArrayList<HashMap<String, Serializable>> relatedObjectEntries =
			new ArrayList<>();

		for (com.liferay.object.model.ObjectEntry objectEntry : objectEntries) {
			HashMap<String, Serializable> values =
				HashMapBuilder.<String, Serializable>put(
					"externalReferenceCode",
					objectEntry.getExternalReferenceCode()
				).put(
					"id", objectEntry.getObjectEntryId()
				).build();

			Map<String, Serializable> objectEntryValues =
				objectEntry.getValues();

			for (String objectFieldName : objectFieldNames) {
				values.put(
					objectFieldName, objectEntryValues.get(objectFieldName));
			}

			relatedObjectEntries.add(values);
		}

		if (Objects.equals(
				objectRelationship.getType(),
				ObjectRelationshipConstants.TYPE_ONE_TO_ONE)) {

			if (relatedObjectEntries.isEmpty()) {
				return null;
			}

			return relatedObjectEntries.get(0);
		}

		return relatedObjectEntries;
	}

	private boolean _isStorefrontObjectRelationship(
			ObjectDefinition objectDefinition,
			ObjectRelationship objectRelationship)
		throws Exception {

		if ((objectRelationship.getObjectDefinitionId1() !=
				objectDefinition.getObjectDefinitionId()) ||
			(objectRelationship.getObjectFieldId2() == 0) ||
			(!Objects.equals(
				objectRelationship.getType(),
				ObjectRelationshipConstants.TYPE_ONE_TO_MANY) &&
			 !Objects.equals(
				 objectRelationship.getType(),
				 ObjectRelationshipConstants.TYPE_ONE_TO_ONE))) {

			return false;
		}

		ObjectDefinition relatedObjectDefinition =
			objectDefinitionLocalService.getObjectDefinition(
				objectRelationship.getObjectDefinitionId2());

		if (!relatedObjectDefinition.isActive() ||
			relatedObjectDefinition.isUnmodifiableSystemObject()) {

			return false;
		}

		String storefrontVisibility = ObjectFieldSettingUtil.getValue(
			ObjectFieldSettingConstants.NAME_STOREFRONT_VISIBILITY,
			_objectFieldLocalService.getObjectField(
				objectRelationship.getObjectFieldId2()));

		if (storefrontVisibility == null) {
			return false;
		}

		return true;
	}

	private void _relateNestedObjectEntry(
			ObjectDefinition objectDefinition,
			ObjectRelationship objectRelationship, long primaryKey,
			long relatedPrimaryKey, ServiceContext serviceContext)
		throws Exception {

		long primaryKey1 = relatedPrimaryKey;
		long primaryKey2 = primaryKey;

		if (objectDefinition.getObjectDefinitionId() ==
				objectRelationship.getObjectDefinitionId1()) {

			primaryKey1 = primaryKey;
			primaryKey2 = relatedPrimaryKey;
		}

		_objectRelationshipService.addObjectRelationshipMappingTableValues(
			objectRelationship.getObjectRelationshipId(), primaryKey1,
			primaryKey2, serviceContext);
	}

	private ObjectEntry _updateObjectEntry(
			long companyId, DTOConverterContext dtoConverterContext,
			ObjectDefinition objectDefinition, ObjectEntry objectEntry,
			boolean partialUpdate)
		throws Exception {

		ObjectEntryManager objectEntryManager =
			_objectEntryManagerRegistry.getObjectEntryManager(
				objectDefinition.getCompanyId(),
				objectDefinition.getStorageType());

		String externalReferenceCode = objectEntry.getExternalReferenceCode();
		String scopeKey = objectDefinition.getScope();

		if (partialUpdate && objectDefinition.isDefaultStorageType()) {
			DefaultObjectEntryManager defaultObjectEntryManager =
				DefaultObjectEntryManagerProvider.provide(objectEntryManager);

			ObjectEntry existingObjectEntry =
				defaultObjectEntryManager.fetchObjectEntry(
					dtoConverterContext, externalReferenceCode,
					objectDefinition, scopeKey);

			if (existingObjectEntry != null) {
				return objectEntryManager.partialUpdateObjectEntry(
					companyId, dtoConverterContext, externalReferenceCode,
					objectDefinition, objectEntry, scopeKey);
			}
		}

		return objectEntryManager.updateObjectEntry(
			companyId, dtoConverterContext, externalReferenceCode,
			objectDefinition, objectEntry, scopeKey);
	}

	@Reference
	private DTOConverterRegistry _dtoConverterRegistry;

	@Reference
	private GroupLocalService _groupLocalService;

	@Reference
	private ObjectEntryLocalService _objectEntryLocalService;

	@Reference
	private ObjectEntryManagerRegistry _objectEntryManagerRegistry;

	@Reference
	private ObjectFieldLocalService _objectFieldLocalService;

	@Reference
	private ObjectRelationshipElementsParserRegistry
		_objectRelationshipElementsParserRegistry;

	@Reference
	private ObjectRelationshipLocalService _objectRelationshipLocalService;

	@Reference
	private ObjectRelationshipService _objectRelationshipService;

	@Reference
	private ObjectScopeProviderRegistry _objectScopeProviderRegistry;

	@Reference
	private UserLocalService _userLocalService;

}