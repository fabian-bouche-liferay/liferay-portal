import {useCallback, useEffect, useState} from 'react';

import {request} from './api.js';
import PrescriptionForm from './PrescriptionForm.jsx';

const CART_API = '/o/headless-commerce-delivery-cart/v1.0';

const CATALOG_API = '/o/headless-commerce-delivery-catalog/v1.0';

const PRESCRIPTION_API = '/o/c/prescriptions';

function getOutOfRangeReasons(prescription, specification) {
	if (!specification) {
		return [];
	}

	const reasons = [];

	for (const side of ['left', 'right']) {
		const cylinder = prescription[`${side}Cylinder`];
		const sphere = prescription[`${side}Sphere`];

		if (
			sphere !== null &&
			sphere !== undefined &&
			((specification.minSphere !== null &&
				sphere < specification.minSphere) ||
				(specification.maxSphere !== null &&
					sphere > specification.maxSphere))
		) {
			reasons.push(
				`${side} sphere ${sphere} is outside ${specification.minSphere} to ${specification.maxSphere}`
			);
		}

		if (
			cylinder !== null &&
			cylinder !== undefined &&
			specification.maxCylinder !== null &&
			Math.abs(cylinder) > specification.maxCylinder
		) {
			reasons.push(
				`${side} cylinder ${cylinder} exceeds ${specification.maxCylinder}`
			);
		}
	}

	return reasons;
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

export default function LensProduct({
	accountId,
	channelId,
	currencyCode,
	productId,
	productName,
	skuId,
}) {
	const [error, setError] = useState(null);
	const [message, setMessage] = useState(null);
	const [prescriptionId, setPrescriptionId] = useState('');
	const [prescriptions, setPrescriptions] = useState([]);
	const [product, setProduct] = useState(null);
	const [quantity, setQuantity] = useState(1);
	const [showForm, setShowForm] = useState(false);

	useEffect(() => {
		const accountParameter = accountId ? `&accountId=${accountId}` : '';

		request(
			`${CATALOG_API}/channels/${channelId}/products/${productId}?nestedFields=productToLensSpecifications${accountParameter}`
		)
			.then(setProduct)
			.catch((exception) => setError(exception.message));
	}, [accountId, channelId, productId]);

	const loadPrescriptions = useCallback(() => {
		if (!accountId) {
			return Promise.resolve();
		}

		const filter = encodeURIComponent(
			`r_accountToPrescriptions_accountEntryId eq '${accountId}'`
		);

		return request(
			`${PRESCRIPTION_API}?filter=${filter}&pageSize=100&sort=dateCreated:desc`
		)
			.then(({items}) => setPrescriptions(items))
			.catch((exception) => setError(exception.message));
	}, [accountId]);

	useEffect(() => {
		loadPrescriptions();
	}, [loadPrescriptions]);

	const specification = product?.productToLensSpecifications?.[0] || null;

	const prescription = prescriptions.find(
		({id}) => String(id) === String(prescriptionId)
	);

	const outOfRangeReasons = prescription
		? getOutOfRangeReasons(prescription, specification)
		: [];

	const addToCart = async () => {
		setError(null);
		setMessage(null);

		try {
			const cartId = await getCartId(accountId, channelId, currencyCode);

			await request(`${CART_API}/carts/${cartId}/items`, {
				body: {
					quantity: Number(quantity),
					r_prescriptionToOrderItems_c_prescriptionId:
						prescription.id,
					skuId: Number(skuId),
				},
				method: 'POST',
			});

			const cart = await request(`${CART_API}/carts/${cartId}`);

			window.Liferay?.fire('current-order-updated', {order: cart});

			setMessage(
				`${productName} added to your cart for ${prescription.patientName}.`
			);
		}
		catch (exception) {
			setError(exception.message);
		}
	};

	return (
		<div className="clarity-optical-lens-product">
			<h2>{product?.name || productName}</h2>

			{product?.shortDescription && <p>{product.shortDescription}</p>}

			{error && <div className="alert alert-danger">{error}</div>}

			{message && <div className="alert alert-success">{message}</div>}

			{specification && (
				<table className="table table-sm">
					<tbody>
						<tr>
							<th>Design</th>
							<td>{specification.design}</td>
						</tr>
						<tr>
							<th>Index</th>
							<td>{specification.lensIndex}</td>
						</tr>
						<tr>
							<th>Sphere Range</th>
							<td>
								{specification.minSphere} to{' '}
								{specification.maxSphere}
							</td>
						</tr>
						<tr>
							<th>Max Cylinder</th>
							<td>{specification.maxCylinder}</td>
						</tr>
					</tbody>
				</table>
			)}

			{!accountId && (
				<div className="alert alert-info">
					Sign in with a business account to order these lenses.
				</div>
			)}

			{accountId && (
				<>
					<div className="form-group">
						<label htmlFor="lens-prescription">Prescription</label>

						<select
							className="form-control"
							id="lens-prescription"
							onChange={(event) =>
								setPrescriptionId(event.target.value)
							}
							value={prescriptionId}
						>
							<option value="">Select a prescription</option>

							{prescriptions.map((item) => (
								<option key={item.id} value={item.id}>
									{item.patientName}
									{item.validUntil
										? ` (valid until ${item.validUntil.slice(0, 10)})`
										: ''}
								</option>
							))}
						</select>

						<button
							className="btn btn-link btn-sm px-0"
							onClick={() => setShowForm(!showForm)}
							type="button"
						>
							{showForm ? 'Cancel' : 'New Prescription'}
						</button>
					</div>

					{showForm && (
						<PrescriptionForm
							accountId={accountId}
							onCreated={async (created) => {
								await loadPrescriptions();

								setPrescriptionId(String(created.id));
								setShowForm(false);
							}}
						/>
					)}

					{outOfRangeReasons.length > 0 && (
						<div className="alert alert-warning">
							This prescription is outside the range of this
							lens: {outOfRangeReasons.join('; ')}.
						</div>
					)}

					<div className="d-flex align-items-end">
						<div className="form-group mb-0 mr-3">
							<label htmlFor="lens-quantity">Pairs</label>

							<input
								className="form-control"
								id="lens-quantity"
								min="1"
								onChange={(event) =>
									setQuantity(event.target.value)
								}
								type="number"
								value={quantity}
							/>
						</div>

						<button
							className="btn btn-primary"
							disabled={
								!prescription ||
								!skuId ||
								outOfRangeReasons.length > 0
							}
							onClick={addToCart}
							type="button"
						>
							Add to Cart
						</button>
					</div>
				</>
			)}
		</div>
	);
}
