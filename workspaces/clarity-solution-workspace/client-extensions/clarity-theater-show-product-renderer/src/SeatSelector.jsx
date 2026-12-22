import {useCallback, useEffect, useMemo, useState} from 'react';

import {addSeatsToCart, getShow} from './api.js';

const COLORS = ['#6b2737', '#2f5d7c', '#8a6d3b', '#3f7d4e', '#5b4b8a'];

const MAX_SEATS = 10;

const STYLES = `
.ctss-layout {
	display: flex;
	flex-wrap: wrap;
	gap: 2rem;
}
.ctss-plan {
	flex: 1 1 520px;
	max-width: 900px;
	position: relative;
	user-select: none;
}
.ctss-plan img {
	border-radius: 0.5rem;
	display: block;
	width: 100%;
}
.ctss-seat {
	align-items: center;
	border: 2px solid #fff;
	border-radius: 50% 50% 35% 35%;
	box-shadow: 0 1px 3px rgba(0, 0, 0, 0.35);
	color: #fff;
	cursor: pointer;
	display: flex;
	font-size: 0.65rem;
	font-weight: 600;
	height: 30px;
	justify-content: center;
	padding: 0;
	position: absolute;
	transform: translate(-50%, -50%);
	transition: transform 0.1s;
	width: 30px;
}
.ctss-seat:hover:not(:disabled) {
	transform: translate(-50%, -50%) scale(1.15);
}
.ctss-seat.selected {
	background: #0b5fff !important;
	outline: 3px solid #fff;
	box-shadow: 0 0 0 5px #0b5fff;
}
.ctss-seat:disabled {
	background: #c7c7cf !important;
	color: #6b6c7e;
	cursor: not-allowed;
}
.ctss-side {
	flex: 0 1 280px;
}
.ctss-swatch {
	border-radius: 50%;
	display: inline-block;
	height: 12px;
	margin-right: 0.4rem;
	vertical-align: middle;
	width: 12px;
}
`;

export default function SeatSelector({
	accountId,
	channelId,
	currencyCode,
	productId,
	productName,
}) {
	const [adding, setAdding] = useState(false);
	const [error, setError] = useState(null);
	const [message, setMessage] = useState(null);
	const [selected, setSelected] = useState([]);
	const [show, setShow] = useState(null);

	const signedIn = Boolean(window.Liferay?.ThemeDisplay?.isSignedIn?.());

	const load = useCallback(async () => {
		try {
			setShow(await getShow({accountId, channelId, productId}));
		}
		catch (loadError) {
			setError(loadError.message);
		}
	}, [accountId, channelId, productId]);

	useEffect(() => {
		if (accountId && accountId !== '0') {
			load();
		}
	}, [accountId, load]);

	const categoriesByKey = useMemo(
		() =>
			new Map(
				(show?.categories || []).map((category, index) => [
					category.key,
					{...category, color: COLORS[index % COLORS.length]},
				])
			),
		[show]
	);

	if (!signedIn || !accountId || accountId === '0') {
		return (
			<div className="alert alert-info">
				Sign in with your account to choose your seats for{' '}
				{productName}.
			</div>
		);
	}

	if (!show) {
		return error ? (
			<div className="alert alert-danger">{error}</div>
		) : (
			<span aria-hidden="true" className="loading-animation" />
		);
	}

	const toggle = (seatNumber) => {
		setMessage(null);
		setError(null);

		setSelected((current) => {
			if (current.includes(seatNumber)) {
				return current.filter((item) => item !== seatNumber);
			}

			if (current.length >= MAX_SEATS) {
				setError(`You can choose up to ${MAX_SEATS} seats at a time.`);

				return current;
			}

			return [...current, seatNumber];
		});
	};

	const seatsByNumber = new Map(
		show.seats.map((seat) => [seat.seatNumber, seat])
	);

	const lines = [...categoriesByKey.values()]
		.map((category) => ({
			...category,
			seatNumbers: selected.filter(
				(seatNumber) =>
					seatsByNumber.get(seatNumber)?.category === category.key
			),
		}))
		.filter((line) => line.seatNumbers.length);

	const total = lines.reduce(
		(sum, line) => sum + (line.price || 0) * line.seatNumbers.length,
		0
	);

	const addToCart = async () => {
		setAdding(true);
		setError(null);
		setMessage(null);

		try {
			const added = await addSeatsToCart({
				accountId,
				channelId,
				currencyCode,
				selection: lines.map((line) => ({
					seatNumbers: line.seatNumbers,
					skuId: line.skuId,
				})),
			});

			setMessage(
				`${productName}: seat${added.length > 1 ? 's' : ''} ${added.join(', ')} added to your cart.`
			);
			setSelected([]);
		}
		catch (addError) {
			setError(addError.message);
			setSelected([]);
		}
		finally {
			setAdding(false);

			await load();
		}
	};

	return (
		<div className="ctss">
			<style>{STYLES}</style>

			<h2 className="h3 mb-3">{productName}</h2>

			<div className="ctss-layout">
				<div className="ctss-plan">
					{show.planURL ? (
						<img alt={`Seating plan for ${productName}`} src={show.planURL} />
					) : (
						<div
							className="bg-light rounded"
							style={{aspectRatio: '10 / 7'}}
						/>
					)}

					{show.seats.map((seat) => {
						const category = categoriesByKey.get(seat.category);
						const taken = show.reserved.has(seat.seatNumber);
						const isSelected = selected.includes(seat.seatNumber);

						return (
							<button
								aria-label={`Seat ${seat.seatNumber}, ${
									category?.name || seat.category
								}${taken ? ', taken' : ''}`}
								aria-pressed={isSelected}
								className={`ctss-seat${
									isSelected ? ' selected' : ''
								}`}
								disabled={taken || !category || adding}
								key={seat.seatNumber}
								onClick={() => toggle(seat.seatNumber)}
								style={{
									background: category?.color,
									left: `${seat.positionX}%`,
									top: `${seat.positionY}%`,
								}}
								title={
									taken
										? `${seat.seatNumber}: taken`
										: `${seat.seatNumber}: ${
												category?.name
											} ${category?.priceFormatted || ''}`
								}
								type="button"
							>
								{seat.seatNumber}
							</button>
						);
					})}
				</div>

				<div className="ctss-side">
					<h3 className="h5">Categories</h3>

					<ul className="list-unstyled">
						{[...categoriesByKey.values()].map((category) => {
							const free = show.seats.filter(
								(seat) =>
									seat.category === category.key &&
									!show.reserved.has(seat.seatNumber)
							).length;

							return (
								<li className="mb-1" key={category.key}>
									<span
										className="ctss-swatch"
										style={{background: category.color}}
									/>
									{category.name} · {category.priceFormatted}{' '}
									<span className="text-secondary">
										({free} free)
									</span>
								</li>
							);
						})}

						<li className="mb-1">
							<span
								className="ctss-swatch"
								style={{background: '#c7c7cf'}}
							/>
							Taken
						</li>
					</ul>

					<h3 className="h5 mt-4">Your seats</h3>

					{lines.length ? (
						<ul className="list-unstyled">
							{lines.map((line) => (
								<li className="mb-1" key={line.key}>
									{line.name}: {line.seatNumbers.join(', ')} ·{' '}
									{line.seatNumbers.length} ×{' '}
									{line.priceFormatted}
								</li>
							))}

							<li className="font-weight-bold mt-2">
								Total:{' '}
								{new Intl.NumberFormat(undefined, {
									currency: currencyCode || 'USD',
									style: 'currency',
								}).format(total)}
							</li>
						</ul>
					) : (
						<p className="text-secondary">
							Click on free seats on the plan to choose them.
						</p>
					)}

					{error && (
						<div className="alert alert-danger" role="alert">
							{error}
						</div>
					)}

					{message && (
						<div className="alert alert-success" role="status">
							{message}
						</div>
					)}

					<button
						className="btn btn-primary btn-block"
						disabled={!lines.length || adding}
						onClick={addToCart}
						type="button"
					>
						{adding
							? 'Adding…'
							: `Add ${selected.length || ''} seat${
									selected.length > 1 ? 's' : ''
								} to cart`}
					</button>
				</div>
			</div>
		</div>
	);
}
