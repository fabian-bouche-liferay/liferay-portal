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
