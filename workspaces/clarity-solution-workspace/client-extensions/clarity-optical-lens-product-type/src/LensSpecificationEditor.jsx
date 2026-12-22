import {useEffect, useState} from 'react';

import {request} from './api.js';

const BASE_URL = '/o/c/lensspecifications';

const FIELDS = [
	{label: 'Design', name: 'design', type: 'text'},
	{label: 'Index', name: 'lensIndex', type: 'number'},
	{label: 'Min Sphere', name: 'minSphere', type: 'number'},
	{label: 'Max Sphere', name: 'maxSphere', type: 'number'},
	{label: 'Max Cylinder', name: 'maxCylinder', type: 'number'},
	{
		help: 'Back office only: never exposed to buyers.',
		label: 'Supplier Cost',
		name: 'supplierCost',
		type: 'number',
	},
];

const RELATIONSHIP_FIELD_NAME = 'r_productToLensSpecifications_CProductId';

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

export default function LensSpecificationEditor({productId}) {
	const [error, setError] = useState(null);
	const [loading, setLoading] = useState(true);
	const [message, setMessage] = useState(null);
	const [specification, setSpecification] = useState(null);
	const [values, setValues] = useState({});

	useEffect(() => {
		const filter = encodeURIComponent(
			`${RELATIONSHIP_FIELD_NAME} eq '${productId}'`
		);

		request(`${BASE_URL}?filter=${filter}&pageSize=1`)
			.then(({items}) => {
				const item = items[0] || null;

				setSpecification(item);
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

			const saved = specification
				? await request(`${BASE_URL}/${specification.id}`, {
						body: payload,
						method: 'PUT',
					})
				: await request(BASE_URL, {body: payload, method: 'POST'});

			setSpecification(saved);
			setValues(saved);
			setMessage('Lens specification saved.');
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
			<h2 className="sheet-title">Optical Lens Specification</h2>

			<p className="sheet-text">
				Stored in the Lens Specification object, related to this
				product. Fields marked for the storefront are shown to buyers
				through the product delivery API.
			</p>

			{error && <div className="alert alert-danger">{error}</div>}

			{message && <div className="alert alert-success">{message}</div>}

			<div className="row">
				{FIELDS.map(({help, label, name, type}) => (
					<div className="col-md-6 form-group" key={name}>
						<label htmlFor={`lens-${name}`}>{label}</label>

						<input
							className="form-control"
							id={`lens-${name}`}
							onChange={(event) =>
								setValues({
									...values,
									[name]: event.target.value,
								})
							}
							step={type === 'number' ? '0.01' : undefined}
							type={type}
							value={values[name] ?? ''}
						/>

						{help && (
							<small className="form-text text-secondary">
								{help}
							</small>
						)}
					</div>
				))}
			</div>

			<div className="sheet-footer">
				<button className="btn btn-primary" type="submit">
					{specification ? 'Save' : 'Create Specification'}
				</button>
			</div>
		</form>
	);
}
