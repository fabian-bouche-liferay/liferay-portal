import {useEffect, useState} from 'react';

import {request} from './api.js';

const CATALOG_API = '/o/headless-commerce-delivery-catalog/v1.0';

const CURRENCY_FORMAT = new Intl.NumberFormat('en-US', {
	currency: 'USD',
	style: 'currency',
});

function getSafeURL(value) {
	try {
		const url = new URL(value, window.location.origin);

		return ['http:', 'https:'].includes(url.protocol) ? url.href : null;
	}
	catch {
		return null;
	}
}

const ROWS = [
	{label: 'Coverage Duration', name: 'coverageDuration'},
	{
		format: (value) => `${value} days`,
		label: 'Grace Period',
		name: 'gracePeriod',
	},
	{label: 'Max Number of Claims', name: 'maxNumberOfClaims'},
	{
		format: (value) => CURRENCY_FORMAT.format(value),
		label: 'Max Claim Value',
		name: 'maxClaimValue',
	},
	{label: 'Replacement Method', name: 'replacementMethod'},
	{label: 'Underwriter', name: 'underwriter'},
	{
		format: (value) => {
			const href = getSafeURL(value);

			return href ? (
				<a
					href={href}
					rel="noopener noreferrer"
					style={{wordBreak: 'break-all'}}
					target="_blank"
				>
					{value}
				</a>
			) : (
				value
			);
		},
		label: 'Terms',
		name: 'termsUrl',
	},
];

export default function ServicePlanDetails({accountId, channelId, productId}) {
	const [error, setError] = useState(null);
	const [servicePlan, setServicePlan] = useState(undefined);

	useEffect(() => {
		const accountParameter = accountId ? `&accountId=${accountId}` : '';

		request(
			`${CATALOG_API}/channels/${channelId}/products/${productId}?nestedFields=productToServicePlans${accountParameter}`
		)
			.then((product) =>
				setServicePlan(product?.productToServicePlans?.[0] || null)
			)
			.catch((exception) => setError(exception.message));
	}, [accountId, channelId, productId]);

	if (error) {
		return <div className="alert alert-danger mt-3">{error}</div>;
	}

	if (servicePlan === undefined) {
		return <span aria-hidden="true" className="loading-animation" />;
	}

	if (!servicePlan) {
		return null;
	}

	const rows = ROWS.filter(
		({name}) =>
			servicePlan[name] !== null &&
			servicePlan[name] !== undefined &&
			servicePlan[name] !== ''
	);

	return (
		<div className="mt-4 service-plan-details">
			<h3 className="h5">Service Plan Details</h3>

			<table className="table table-sm">
				<tbody>
					{rows.map(({format, label, name}) => (
						<tr key={name}>
							<th className="font-weight-semi-bold" scope="row">
								{label}
							</th>

							<td>
								{format
									? format(servicePlan[name])
									: servicePlan[name]}
							</td>
						</tr>
					))}
				</tbody>
			</table>
		</div>
	);
}
