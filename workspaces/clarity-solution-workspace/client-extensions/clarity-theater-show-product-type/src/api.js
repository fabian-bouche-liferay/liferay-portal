/* global Liferay */

const CATALOG_API = '/o/headless-commerce-admin-catalog/v1.0';

const OPTION_KEY_SEAT_CATEGORY = 'seat-category';

const OPTION_KEY_SEATS = 'seats';

export async function request(url, {body, method = 'GET'} = {}) {
	const response = await fetch(url, {
		body: body ? JSON.stringify(body) : undefined,
		headers: {
			'Accept': 'application/json',
			'Content-Type': 'application/json',
			'x-csrf-token': Liferay.authToken,
		},
		method,
	});

	if (response.status === 204) {
		return null;
	}

	const json = await response.json().catch(() => null);

	if (!response.ok) {
		throw new Error(
			json?.title || json?.detail || `HTTP ${response.status}`
		);
	}

	return json;
}

function filter(expression) {
	return encodeURIComponent(expression);
}

export function getSeatingPlanERC(productId) {
	return `SEATING_PLAN_${productId}`;
}

/**
 * The attachment `src` carries the portal's configured protocol and host,
 * which may differ from the page's: keep only its path.
 */
export function toRelativeURL(src) {
	try {
		const url = new URL(src, window.location.origin);

		return url.pathname + url.search;
	}
	catch (error) {
		return src;
	}
}

export async function getSeatingPlan(productId) {
	const page = await request(
		`${CATALOG_API}/products/${productId}/attachments?pageSize=100`
	);

	return (
		page.items.find(
			(attachment) =>
				attachment.externalReferenceCode ===
				getSeatingPlanERC(productId)
		) || null
	);
}

function readAsBase64(file) {
	return new Promise((resolve, reject) => {
		const reader = new FileReader();

		reader.onerror = () => reject(reader.error);
		reader.onload = () => resolve(String(reader.result).split(',')[1]);

		reader.readAsDataURL(file);
	});
}

export async function uploadSeatingPlan(productId, file) {
	const current = await getSeatingPlan(productId);

	if (current) {
		await request(`${CATALOG_API}/attachment/${current.id}`, {
			method: 'DELETE',
		});
	}

	return request(`${CATALOG_API}/products/${productId}/attachments/by-base64`, {
		body: {
			attachment: await readAsBase64(file),
			contentType: file.type,
			externalReferenceCode: getSeatingPlanERC(productId),
			galleryEnabled: false,
			neverExpire: true,
			priority: 0,
			title: {en_US: 'Seating Plan'},
		},
		method: 'POST',
	});
}

/**
 * Returns the seat categories: the values of the product's SKU contributor
 * option `seat-category`. Each SKU of a show is one category.
 */
export async function getSeatCategories(productId) {
	const page = await request(
		`${CATALOG_API}/products/${productId}/productOptions?pageSize=50`
	);

	const productOption = page.items.find(
		(item) => item.key === OPTION_KEY_SEAT_CATEGORY
	);

	if (!productOption) {
		return [];
	}

	const values = await request(
		`${CATALOG_API}/productOptions/${productOption.id}/productOptionValues?pageSize=50&sort=priority:asc`
	);

	return values.items
		.sort((a, b) => a.key.localeCompare(b.key))
		.map((value) => ({
		key: value.key,
		name: value.name?.[Liferay.ThemeDisplay.getLanguageId()] ||
			Object.values(value.name || {})[0] ||
			value.key,
	}));
}

/**
 * The cart line carries the seats the buyer chose in the product's text
 * option `seats`, which only keeps options the product declares. Attach the
 * catalog option to the show if it is missing.
 */
export async function ensureSeatsOption(productId) {
	const page = await request(
		`${CATALOG_API}/products/${productId}/productOptions?pageSize=50`
	);

	if (page.items.some((item) => item.key === OPTION_KEY_SEATS)) {
		return false;
	}

	const options = await request(
		`${CATALOG_API}/options?filter=${filter(`key eq '${OPTION_KEY_SEATS}'`)}`
	);

	let option = options.items[0];

	if (!option) {
		option = await request(`${CATALOG_API}/options`, {
			body: {
				facetable: false,
				fieldType: 'text',
				key: OPTION_KEY_SEATS,
				name: {en_US: 'Seats'},
				required: false,
				skuContributor: false,
			},
			method: 'POST',
		});
	}

	await request(`${CATALOG_API}/products/${productId}/productOptions`, {
		body: [
			{
				fieldType: 'text',
				key: OPTION_KEY_SEATS,
				name: option.name,
				optionId: option.id,
				required: false,
				skuContributor: false,
			},
		],
		method: 'POST',
	});

	return true;
}

export async function getSeats(productId) {
	const page = await request(
		`/o/c/theaterseats?pageSize=500&filter=${filter(
			`r_productToTheaterSeats_CProductId eq '${productId}'`
		)}`
	);

	return page.items.map(toSeat);
}

export async function getReservedSeatNumbers(productId) {
	const page = await request(
		`/o/c/seatreservations?pageSize=500&fields=seatNumber&filter=${filter(
			`r_productToSeatReservations_CProductId eq '${productId}'`
		)}`
	);

	return new Set(page.items.map((item) => item.seatNumber));
}

function toSeat(entry) {
	return {
		category: entry.category,
		id: entry.id,
		positionX: Number(entry.positionX),
		positionY: Number(entry.positionY),
		seatNumber: entry.seatNumber,
	};
}

export async function addSeat(productId, seat) {
	return toSeat(
		await request('/o/c/theaterseats', {
			body: {
				category: seat.category,
				positionX: seat.positionX,
				positionY: seat.positionY,
				r_productToTheaterSeats_CProductId: Number(productId),
				seatNumber: seat.seatNumber,
			},
			method: 'POST',
		})
	);
}

export async function updateSeat(seat) {
	return toSeat(
		await request(`/o/c/theaterseats/${seat.id}`, {
			body: {
				category: seat.category,
				positionX: seat.positionX,
				positionY: seat.positionY,
				seatNumber: seat.seatNumber,
			},
			method: 'PATCH',
		})
	);
}

export function deleteSeat(seat) {
	return request(`/o/c/theaterseats/${seat.id}`, {method: 'DELETE'});
}
