import {useState} from 'react';

import {request} from './api.js';

const FIELDS = [
	{label: 'Right Sphere', name: 'rightSphere'},
	{label: 'Right Cylinder', name: 'rightCylinder'},
	{integer: true, label: 'Right Axis', name: 'rightAxis'},
	{label: 'Left Sphere', name: 'leftSphere'},
	{label: 'Left Cylinder', name: 'leftCylinder'},
	{integer: true, label: 'Left Axis', name: 'leftAxis'},
	{label: 'Addition', name: 'addition'},
	{label: 'Pupillary Distance', name: 'pupillaryDistance'},
];

export default function PrescriptionForm({accountId, onCreated}) {
	const [error, setError] = useState(null);
	const [values, setValues] = useState({patientName: '', validUntil: ''});

	const submit = async (event) => {
		event.preventDefault();

		const body = {
			patientName: values.patientName,
			r_accountToPrescriptions_accountEntryId: Number(accountId),
		};

		for (const {integer, name} of FIELDS) {
			if (values[name] !== undefined && values[name] !== '') {
				body[name] = integer
					? parseInt(values[name], 10)
					: Number(values[name]);
			}
		}

		if (values.validUntil) {
			body.validUntil = values.validUntil;
		}

		try {
			onCreated(
				await request('/o/c/prescriptions', {body, method: 'POST'})
			);
		}
		catch (exception) {
			setError(exception.message);
		}
	};

	const input = (name, label, type = 'number', step = '0.25') => (
		<div className="col-md-3 form-group" key={name}>
			<label htmlFor={`prescription-${name}`}>{label}</label>

			<input
				className="form-control form-control-sm"
				id={`prescription-${name}`}
				onChange={(event) =>
					setValues({...values, [name]: event.target.value})
				}
				required={name === 'patientName'}
				step={type === 'number' ? step : undefined}
				type={type}
				value={values[name] ?? ''}
			/>
		</div>
	);

	return (
		<form className="border p-3 mb-3 rounded" onSubmit={submit}>
			{error && <div className="alert alert-danger">{error}</div>}

			<div className="row">
				{input('patientName', 'Patient Name', 'text')}
				{input('validUntil', 'Valid Until', 'date')}
			</div>

			<div className="row">
				{FIELDS.map(({integer, label, name}) =>
					input(name, label, 'number', integer ? '1' : '0.25')
				)}
			</div>

			<button className="btn btn-secondary btn-sm" type="submit">
				Save Prescription
			</button>
		</form>
	);
}
