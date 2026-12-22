import {useCallback, useEffect, useMemo, useRef, useState} from 'react';

import {
	addSeat,
	deleteSeat,
	ensureSeatsOption,
	getReservedSeatNumbers,
	getSeatCategories,
	getSeatingPlan,
	getSeats,
	toRelativeURL,
	updateSeat,
	uploadSeatingPlan,
} from './api.js';

const COLORS = ['#6b2737', '#2f5d7c', '#8a6d3b', '#3f7d4e', '#5b4b8a'];

const STYLES = `
.ctse {
	font-size: 0.875rem;
}
.ctse-toolbar {
	align-items: flex-end;
	display: flex;
	flex-wrap: wrap;
	gap: 1rem;
	margin-bottom: 1rem;
}
.ctse-plan {
	border: 1px solid #e7e7ed;
	border-radius: 0.5rem;
	cursor: crosshair;
	max-width: 900px;
	position: relative;
	user-select: none;
}
.ctse-plan img {
	border-radius: 0.5rem;
	display: block;
	pointer-events: none;
	width: 100%;
}
.ctse-seat {
	align-items: center;
	border: 2px solid #fff;
	border-radius: 50% 50% 35% 35%;
	box-shadow: 0 1px 3px rgba(0, 0, 0, 0.35);
	color: #fff;
	cursor: grab;
	display: flex;
	font-size: 0.65rem;
	font-weight: 600;
	height: 30px;
	justify-content: center;
	position: absolute;
	transform: translate(-50%, -50%);
	width: 30px;
}
.ctse-seat.selected {
	outline: 3px solid #0b5fff;
	outline-offset: 2px;
}
.ctse-seat.reserved::after {
	content: '🔒';
	font-size: 0.6rem;
	position: absolute;
	right: -8px;
	top: -8px;
}
.ctse-legend {
	display: flex;
	flex-wrap: wrap;
	gap: 1rem;
	margin-top: 0.75rem;
}
.ctse-swatch {
	border-radius: 50%;
	display: inline-block;
	height: 12px;
	margin-right: 0.35rem;
	vertical-align: middle;
	width: 12px;
}
.ctse-panel {
	background: #f7f8f9;
	border-radius: 0.5rem;
	display: flex;
	flex-wrap: wrap;
	gap: 0.75rem;
	margin-top: 1rem;
	max-width: 900px;
	padding: 0.75rem 1rem;
}
`;

function nextSeatNumber(seatNumber) {
	const match = /^(.*?)(\d+)$/.exec(seatNumber || '');

	if (!match) {
		return seatNumber ? `${seatNumber}1` : '';
	}

	return match[1] + (Number(match[2]) + 1);
}

function round(value) {
	return Math.round(value * 100) / 100;
}

export default function SeatingPlanEditor({productId}) {
	const [categories, setCategories] = useState([]);
	const [category, setCategory] = useState('');
	const [error, setError] = useState(null);
	const [loading, setLoading] = useState(true);
	const [message, setMessage] = useState(null);
	const [plan, setPlan] = useState(null);
	const [reserved, setReserved] = useState(new Set());
	const [seatNumber, setSeatNumber] = useState('');
	const [seats, setSeats] = useState([]);
	const [selectedId, setSelectedId] = useState(null);
	const [uploading, setUploading] = useState(false);

	const dragRef = useRef(null);
	const planRef = useRef(null);

	const colorOf = useMemo(() => {
		const map = new Map(
			categories.map((item, index) => [
				item.key.toLowerCase(),
				COLORS[index % COLORS.length],
			])
		);

		return (key) => map.get(String(key).toLowerCase()) || '#6b6c7e';
	}, [categories]);

	const run = useCallback(async (action) => {
		setError(null);

		try {
			return await action();
		}
		catch (actionError) {
			setError(actionError.message);
		}
	}, []);

	useEffect(() => {
		run(async () => {
			const [loadedCategories, loadedPlan, loadedSeats, loadedReserved] =
				await Promise.all([
					getSeatCategories(productId),
					getSeatingPlan(productId),
					getSeats(productId),
					getReservedSeatNumbers(productId),
					ensureSeatsOption(productId).then((attached) => {
						if (attached) {
							setMessage(
								'The "seats" option was added to this show, so that cart lines carry the chosen seats.'
							);
						}
					}),
				]);

			setCategories(loadedCategories);
			setCategory(loadedCategories[0]?.key || '');
			setPlan(loadedPlan);
			setReserved(loadedReserved);
			setSeats(loadedSeats);
			setSeatNumber(
				`${(loadedCategories[0]?.name || 'A').charAt(0).toUpperCase()}1`
			);
		}).finally(() => setLoading(false));
	}, [productId, run]);

	const selected = seats.find((seat) => seat.id === selectedId) || null;

	const toPosition = (event) => {
		const rect = planRef.current.getBoundingClientRect();

		return {
			positionX: round(
				Math.min(100, Math.max(0, ((event.clientX - rect.left) / rect.width) * 100))
			),
			positionY: round(
				Math.min(100, Math.max(0, ((event.clientY - rect.top) / rect.height) * 100))
			),
		};
	};

	const onPlanClick = (event) => {
		if (event.target !== planRef.current || !category) {
			return;
		}

		const number = seatNumber.trim();

		if (!number) {
			setError('Enter the number of the seat to place.');

			return;
		}

		if (seats.some((seat) => seat.seatNumber === number)) {
			setError(`Seat ${number} is already on the plan.`);

			return;
		}

		run(async () => {
			const seat = await addSeat(productId, {
				category,
				seatNumber: number,
				...toPosition(event),
			});

			setSeats((current) => [...current, seat]);
			setSeatNumber(nextSeatNumber(number));
		});
	};

	const onSeatPointerDown = (event, seat) => {
		event.stopPropagation();

		setSelectedId(seat.id);

		dragRef.current = {moved: false, seat};

		event.currentTarget.setPointerCapture(event.pointerId);
	};

	const onSeatPointerMove = (event) => {
		const drag = dragRef.current;

		if (!drag) {
			return;
		}

		drag.moved = true;

		const position = toPosition(event);

		setSeats((current) =>
			current.map((seat) =>
				seat.id === drag.seat.id ? {...seat, ...position} : seat
			)
		);
	};

	const onSeatPointerUp = (event) => {
		const drag = dragRef.current;

		dragRef.current = null;

		if (!drag?.moved) {
			return;
		}

		const moved = {...drag.seat, ...toPosition(event)};

		run(() => updateSeat(moved));
	};

	const saveSelected = (changes) => {
		const seat = {...selected, ...changes};

		if (
			changes.seatNumber !== undefined &&
			seats.some(
				(item) =>
					item.id !== seat.id && item.seatNumber === seat.seatNumber
			)
		) {
			setError(`Seat ${seat.seatNumber} is already on the plan.`);

			return;
		}

		run(async () => {
			const updated = await updateSeat(seat);

			setSeats((current) =>
				current.map((item) => (item.id === updated.id ? updated : item))
			);
		});
	};

	const removeSelected = () => {
		run(async () => {
			await deleteSeat(selected);

			setSeats((current) =>
				current.filter((item) => item.id !== selected.id)
			);
			setSelectedId(null);
		});
	};

	const onUpload = (event) => {
		const file = event.target.files?.[0];

		event.target.value = '';

		if (!file) {
			return;
		}

		setUploading(true);

		run(async () => {
			setPlan(await uploadSeatingPlan(productId, file));
			setMessage(
				'Seating plan uploaded. Seat positions are kept relative to the plan.'
			);
		}).finally(() => setUploading(false));
	};

	if (loading) {
		return <span aria-hidden="true" className="loading-animation" />;
	}

	return (
		<div className="ctse sheet">
			<style>{STYLES}</style>

			<h2 className="sheet-title">Seating Plan</h2>

			<p className="text-secondary">
				Upload the plan of the hall, then click on it to place each
				seat. Drag a seat to move it, click it to change its number or
				category. Each category is sold through the SKU with the same
				seat category.
			</p>

			{error && (
				<div className="alert alert-danger" role="alert">
					{error}
				</div>
			)}

			{message && (
				<div className="alert alert-info" role="status">
					{message}
				</div>
			)}

			{!categories.length && (
				<div className="alert alert-warning" role="alert">
					This show has no &quot;seat-category&quot; option. Add it
					as a SKU contributor option, with one value and one SKU per
					seat category, before placing seats.
				</div>
			)}

			<div className="ctse-toolbar">
				<div>
					<label className="d-block" htmlFor="ctse-plan-file">
						{plan ? 'Replace the plan' : 'Upload the plan'}
					</label>

					<input
						accept="image/*"
						disabled={uploading}
						id="ctse-plan-file"
						onChange={onUpload}
						type="file"
					/>
				</div>

				<div>
					<label className="d-block" htmlFor="ctse-category">
						Category of new seats
					</label>

					<select
						className="form-control"
						id="ctse-category"
						onChange={(event) => setCategory(event.target.value)}
						value={category}
					>
						{categories.map((item) => (
							<option key={item.key} value={item.key}>
								{item.name}
							</option>
						))}
					</select>
				</div>

				<div>
					<label className="d-block" htmlFor="ctse-seat-number">
						Next seat number
					</label>

					<input
						className="form-control"
						id="ctse-seat-number"
						onChange={(event) => setSeatNumber(event.target.value)}
						value={seatNumber}
					/>
				</div>
			</div>

			{plan ? (
				<div
					className="ctse-plan"
					onClick={onPlanClick}
					ref={planRef}
				>
					<img alt="Seating plan" src={toRelativeURL(plan.src)} />

					{seats.map((seat) => (
						<div
							className={`ctse-seat${
								seat.id === selectedId ? ' selected' : ''
							}${reserved.has(seat.seatNumber) ? ' reserved' : ''}`}
							key={seat.id}
							onPointerDown={(event) =>
								onSeatPointerDown(event, seat)
							}
							onPointerMove={onSeatPointerMove}
							onPointerUp={onSeatPointerUp}
							style={{
								background: colorOf(seat.category),
								left: `${seat.positionX}%`,
								top: `${seat.positionY}%`,
							}}
							title={`${seat.seatNumber} (${seat.category})`}
						>
							{seat.seatNumber}
						</div>
					))}
				</div>
			) : (
				<div className="alert alert-secondary">
					No seating plan yet: upload an image of the hall.
				</div>
			)}

			<div className="ctse-legend">
				{categories.map((item) => (
					<span key={item.key}>
						<span
							className="ctse-swatch"
							style={{background: colorOf(item.key)}}
						/>
						{item.name}:{' '}
						{
							seats.filter(
								(seat) =>
									seat.category.toLowerCase() ===
									item.key.toLowerCase()
							).length
						}{' '}
						seats
					</span>
				))}

				<span>Total: {seats.length} seats</span>

				{reserved.size > 0 && (
					<span>🔒 {reserved.size} held in carts</span>
				)}
			</div>

			{selected && (
				<div className="ctse-panel">
					<strong className="align-self-center">
						Seat {selected.seatNumber}
					</strong>

					<input
						aria-label="Seat number"
						className="form-control"
						defaultValue={selected.seatNumber}
						key={`number-${selected.id}`}
						onBlur={(event) => {
							const value = event.target.value.trim();

							if (value && value !== selected.seatNumber) {
								saveSelected({seatNumber: value});
							}
						}}
						style={{width: '8rem'}}
					/>

					<select
						aria-label="Seat category"
						className="form-control"
						onChange={(event) =>
							saveSelected({category: event.target.value})
						}
						style={{width: '10rem'}}
						value={
							categories.find(
								(item) =>
									item.key.toLowerCase() ===
									selected.category.toLowerCase()
							)?.key || selected.category
						}
					>
						{categories.map((item) => (
							<option key={item.key} value={item.key}>
								{item.name}
							</option>
						))}
					</select>

					<button
						className="btn btn-secondary btn-sm"
						disabled={reserved.has(selected.seatNumber)}
						onClick={removeSelected}
						title={
							reserved.has(selected.seatNumber)
								? 'This seat is held in a cart.'
								: undefined
						}
						type="button"
					>
						Delete
					</button>

					<button
						className="btn btn-unstyled btn-sm"
						onClick={() => setSelectedId(null)}
						type="button"
					>
						Close
					</button>
				</div>
			)}
		</div>
	);
}
