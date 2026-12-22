import {StrictMode} from 'react';
import {createRoot} from 'react-dom/client';

import SeatSelector from './SeatSelector.jsx';

class SeatSelectorElement extends HTMLElement {
	connectedCallback() {
		if (!this.root) {
			this.root = createRoot(this);
		}

		this.root.render(
			<StrictMode>
				<SeatSelector
					accountId={this.getAttribute('account-id')}
					channelId={this.getAttribute('channel-id')}
					currencyCode={this.getAttribute('currency-code')}
					productId={this.getAttribute('product-id')}
					productName={this.getAttribute('product-name')}
				/>
			</StrictMode>
		);
	}

	disconnectedCallback() {
		this.root?.unmount();
		this.root = null;
	}
}

const ELEMENT_NAME = 'clarity-theater-seat-selector';

if (!customElements.get(ELEMENT_NAME)) {
	customElements.define(ELEMENT_NAME, SeatSelectorElement);
}
