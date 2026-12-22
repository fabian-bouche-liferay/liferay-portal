/**
 * SPDX-FileCopyrightText: (c) 2026 Liferay, Inc. https://liferay.com
 * SPDX-License-Identifier: LGPL-2.1-or-later OR LicenseRef-Liferay-DXP-EULA-2.0.0-2023-06
 */

package com.clarity.solution;

import com.liferay.client.extension.util.spring.boot3.client.LiferayOAuth2AccessTokenManager;

import java.net.URI;

import java.time.LocalDate;

import java.util.Objects;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;

import org.json.JSONArray;
import org.json.JSONObject;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Tells the prescription managers, through the Notify Expiring Soon action of
 * Prescription, about each prescription that expires within the next days.
 *
 * <p>
 * A prescription is notified once for a given end of validity: its
 * <code>lastNotifiedValidUntil</code> keeps the <code>validUntil</code> that was
 * notified, so a renewed prescription is notified again when its new end of
 * validity comes near.
 * </p>
 *
 * @author Fabian Bouché
 */
@Component
public class PrescriptionExpirationJob extends ClarityBaseRestController {

	@Scheduled(cron = "${clarity.prescription.expiration.cron:0 0 7 * * *}")
	public void run() {
		CallLogUtil.begin();

		int notified = 0;

		try {
			String authorization =
				_liferayOAuth2AccessTokenManager.getAuthorization(
					"clarity-solution-etc-spring-boot-oahs");

			LocalDate today = LocalDate.now();

			for (int page = 1;; page++) {
				JSONObject jsonObject = new JSONObject(
					get(
						authorization,
						_getURI(
							"/o/c/prescriptions",
							"fields",
							"id,lastNotifiedValidUntil,patientName,validUntil",
							"filter",
							String.format(
								"validUntil ge %s and validUntil le %s", today,
								today.plusDays(_days)),
							"page", String.valueOf(page), "pageSize", "100")));

				JSONArray itemsJSONArray = jsonObject.getJSONArray("items");

				for (int i = 0; i < itemsJSONArray.length(); i++) {
					if (_notify(
							authorization,
							itemsJSONArray.getJSONObject(i))) {

						notified++;
					}
				}

				if (page >= jsonObject.optInt("lastPage", 1)) {
					break;
				}
			}
		}
		catch (Exception exception) {
			_log.error("Unable to notify the expiring prescriptions", exception);
		}
		finally {
			int calls = CallLogUtil.end();

			if (_log.isInfoEnabled()) {
				_log.info(
					String.format(
						"JOB prescription expiration: %d notified, %d calls " +
							"to Liferay",
						notified, calls));
			}
		}
	}

	private URI _getURI(String path, String... queryParameters) {
		UriComponentsBuilder uriComponentsBuilder =
			UriComponentsBuilder.fromUriString(
				lxcDXPServerProtocol + "://" + lxcDXPMainDomain + path);

		for (int i = 0; i < queryParameters.length; i += 2) {
			uriComponentsBuilder.queryParam(
				queryParameters[i], queryParameters[i + 1]);
		}

		return uriComponentsBuilder.encode(
		).build(
		).toUri();
	}

	private boolean _notify(
		String authorization, JSONObject prescriptionJSONObject) {

		String validUntil = prescriptionJSONObject.optString("validUntil");

		if (Objects.equals(
				validUntil,
				prescriptionJSONObject.optString("lastNotifiedValidUntil"))) {

			return false;
		}

		long id = prescriptionJSONObject.getLong("id");

		try {
			put(
				authorization, "",
				_getURI(
					"/o/c/prescriptions/" + id +
						"/object-actions/notifyExpiringSoon"));

			patch(
				authorization,
				new JSONObject(
				).put(
					"lastNotifiedValidUntil", validUntil
				).toString(),
				_getURI("/o/c/prescriptions/" + id));

			return true;
		}
		catch (Exception exception) {
			_log.error("Unable to notify prescription " + id, exception);

			return false;
		}
	}

	private static final Log _log = LogFactory.getLog(
		PrescriptionExpirationJob.class);

	@Value("${clarity.prescription.expiration.days:30}")
	private int _days;

	@Autowired
	private LiferayOAuth2AccessTokenManager _liferayOAuth2AccessTokenManager;

}
