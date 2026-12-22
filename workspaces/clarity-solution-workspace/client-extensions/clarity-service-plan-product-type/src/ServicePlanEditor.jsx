import {useEffect, useState} from 'react';

import {request} from './api.js';

const BASE_URL = '/o/c/serviceplans';

const FIELDS = [
	{
		label: 'Coverage Duration',
		name: 'coverageDuration',
		options: ['12 months', '24 months', '36 months', 'Custom'],
		required: true,
		type: 'select',
	},
	{
		label: 'Grace Period (Days)',
		min: 0,
		name: 'gracePeriod',
		step: '1',
		type: 'number',
	},
	{
		label: 'Max Number of Claims',
		min: 0,
		name: 'maxNumberOfClaims',
		step: '1',
		type: 'number',
	},
	{
		label: 'Max Claim Value (USD)',
		min: 0,
		name: 'maxClaimValue',
		step: '0.01',
		type: 'number',
	},
	{
		label: 'Replacement Method',
		name: 'replacementMethod',
		options: ['Repair', 'Repair or Replace', 'Replace'],
		type: 'select',
	},
	{label: 'Underwriter', name: 'underwriter', type: 'text'},
	{label: 'Terms URL', name: 'termsUrl', type: 'url'},
];

const RELATIONSHIP_FIELD_NAME = 'r_productToServicePlans_CProductId';

function toPayload(values, productId) {
	const payload = {[RELATIONSHIP_FIELD_NAME]: Number(productId)};

	for (const {name, type} of FIELDS) {
		const value = values[name];

		if (value === '' || value === undefined || value === null) {
			payload[name] = null;
		}
		else {
			payload[name] = type === 'number' ? Number(value) : value;
		}
	}

	return payload;
}

function Field({field, onChange, value}) {
	const {label, min, name, options, required, step, type} = field;

	const id = `service-plan-${name}`;

	return (
		<div className="col-md-6 form-group">
			<label htmlFor={id}>
				{label}

				{required && (
					<span className="reference-mark text-warning"> *</span>
				)}
			</label>

			{options ? (
				<select
					className="form-control"
					id={id}
					onChange={(event) => onChange(event.target.value)}
					required={required}
					value={value ?? ''}
				>
					<option value="" />

					{options.map((option) => (
						<option key={option} value={option}>
							{option}
						</option>
					))}
				</select>
			) : (
				<input
					className="form-control"
					id={id}
					min={min}
					onChange={(event) => onChange(event.target.value)}
					required={required}
					step={step}
					type={type}
					value={value ?? ''}
				/>
			)}
		</div>
	);
}

export default function ServicePlanEditor({productId}) {
	const [error, setError] = useState(null);
	const [loading, setLoading] = useState(true);
	const [message, setMessage] = useState(null);
	const [servicePlan, setServicePlan] = useState(null);
	const [values, setValues] = useState({});

	useEffect(() => {
		const filter = encodeURIComponent(
			`${RELATIONSHIP_FIELD_NAME} eq '${productId}'`
		);

		request(`${BASE_URL}?filter=${filter}&pageSize=1`)
			.then(({items}) => {
				const item = items[0] || null;

				setServicePlan(item);
				setValues(item || {});
			})
			.catch((exception) => setError(exception.message))
			.finally(() => setLoading(false));
	}, [productId]);

	const save = async (event) => {
		event.preventDefault();

		setError(null);
		setMessage(null);

		try {
			const payload = toPayload(values, productId);

			const saved = servicePlan
				? await request(`${BASE_URL}/${servicePlan.id}`, {
						body: payload,
						method: 'PUT',
					})
				: await request(BASE_URL, {body: payload, method: 'POST'});

			setServicePlan(saved);
			setValues(saved);
			setMessage('Service plan settings saved.');
		}
		catch (exception) {
			setError(exception.message);
		}
	};

	if (loading) {
		return <span aria-hidden="true" className="loading-animation" />;
	}

	return (
		<form className="sheet sheet-lg" onSubmit={save}>
			<h2 className="sheet-title">Service Plan Settings</h2>

			<p className="sheet-text">
				Stored in the Service Plan object, related to this product, and
				shown to buyers on the product page.
			</p>

			{error && <div className="alert alert-danger">{error}</div>}

			{message && <div className="alert alert-success">{message}</div>}

			<div className="row">
				{FIELDS.map((field) => (
					<Field
						field={field}
						key={field.name}
						onChange={(value) =>
							setValues({...values, [field.name]: value})
						}
						value={values[field.name]}
					/>
				))}
			</div>

			<div className="sheet-footer">
				<button className="btn btn-primary" type="submit">
					Save
				</button>
			</div>
		</form>
	);
}
