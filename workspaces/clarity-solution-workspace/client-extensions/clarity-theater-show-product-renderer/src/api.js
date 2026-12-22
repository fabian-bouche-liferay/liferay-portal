/* global Liferay */

const CART_API = '/o/headless-commerce-delivery-cart/v1.0';

const CATALOG_API = '/o/headless-commerce-delivery-catalog/v1.0';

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
			json?.detail || json?.title || `HTTP ${response.status}`
		);
	}

	return json;
}

function toRelativeURL(src) {
	try {
		const url = new URL(src, window.location.origin);

		return url.pathname + url.search;
	}
	catch (error) {
		return src;
	}
}

/**
 * Loads what the buyer needs to choose seats, through the storefront APIs
 * only: the plan is a product attachment, the seats and the seats already
 * held in carts are object entries related to the product, and each seat
 * category is a SKU.
 */
export async function getShow({accountId, channelId, productId}) {
	const query = `accountId=${accountId}`;

	const [attachments, product, skus] = await Promise.all([
		request(
			`${CATALOG_API}/channels/${channelId}/products/${productId}/attachments?${query}&pageSize=100`
		),
		request(
			`${CATALOG_API}/channels/${channelId}/products/${productId}?${query}&nestedFields=productToSeatReservations,productToTheaterSeats`
		),
		request(
			`${CATALOG_API}/channels/${channelId}/products/${productId}/skus?${query}&pageSize=50`
		),
	]);

	const plan = attachments.items.find(
		(attachment) =>
			attachment.externalReferenceCode === `SEATING_PLAN_${productId}`
	);

	const categories = skus.items
		.filter((sku) => sku.purchasable)
		.map((sku) => {
			const skuOption = (sku.skuOptions || []).find(
				(item) => item.skuOptionKey === 'seat-category'
			);

			return {
				key: String(skuOption?.skuOptionValueKey || '').toLowerCase(),
				name: skuOption?.skuOptionValueNames?.[0] || sku.sku,
				price: sku.price?.price,
				priceFormatted: sku.price?.priceFormatted,
				skuId: sku.id,
			};
		})
		.filter((category) => category.key)
		.sort((a, b) => a.key.localeCompare(b.key));

	return {
		categories,
		planURL: plan ? toRelativeURL(plan.src) : null,
		reserved: new Set(
			(product.productToSeatReservations || []).map(
				(reservation) => reservation.seatNumber
			)
		),
		seats: (product.productToTheaterSeats || []).map((seat) => ({
			category: String(seat.category).toLowerCase(),
			positionX: Number(seat.positionX),
			positionY: Number(seat.positionY),
			seatNumber: seat.seatNumber,
		})),
	};
}

async function getCartId(accountId, channelId, currencyCode) {
	const orderId = window.Liferay?.CommerceContext?.order?.orderId;

	if (orderId) {
		return orderId;
	}

	const cart = await request(`${CART_API}/channels/${channelId}/carts`, {
		body: {accountId: Number(accountId), currencyCode},
		method: 'POST',
	});

	return cart.id;
}

/**
 * Adds one cart line per category, carrying its seats in the `seats` option.
 * Liferay holds the seats of each new line on the server, through the Hold
 * Chosen Seats action of Order Item. A line whose seats could not all be held
 * is removed by that action, so a line missing from the cart afterwards means
 * that another buyer took one of its seats in the meantime.
 */
export async function addSeatsToCart({
	accountId,
	channelId,
	currencyCode,
	selection,
}) {
	const cartId = await getCartId(accountId, channelId, currencyCode);

	const added = [];

	for (const {seatNumbers, skuId} of selection) {
		const cartItem = await request(`${CART_API}/carts/${cartId}/items`, {
			body: {
				options: JSON.stringify([{key: 'seats', value: seatNumbers}]),
				quantity: seatNumbers.length,
				skuId,
			},
			method: 'POST',
		});

		added.push({cartItemId: cartItem.id, seatNumbers});
	}

	const cart = await request(`${CART_API}/carts/${cartId}?nestedFields=cartItems`);

	window.Liferay?.fire('current-order-updated', {order: cart});

	const cartItemIds = new Set((cart.cartItems || []).map((item) => item.id));

	const lost = added.filter(({cartItemId}) => !cartItemIds.has(cartItemId));

	if (lost.length) {
		throw new Error(
			`Seats ${lost
				.flatMap(({seatNumbers}) => seatNumbers)
				.join(', ')} could not all be held: another buyer may have just taken one of them.`
		);
	}

	return added.flatMap(({seatNumbers}) => seatNumbers);
}
