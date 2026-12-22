import {StrictMode} from 'react';
import {createRoot} from 'react-dom/client';

import LensProduct from './LensProduct.jsx';

class LensProductRendererElement extends HTMLElement {
	connectedCallback() {
		this.root = createRoot(this);

		this.root.render(
			<StrictMode>
				<LensProduct
					accountId={this.getAttribute('account-id')}
					channelId={this.getAttribute('channel-id')}
					currencyCode={this.getAttribute('currency-code')}
					productId={this.getAttribute('product-id')}
					productName={this.getAttribute('product-name')}
					skuId={this.getAttribute('sku-id')}
				/>
			</StrictMode>
		);
	}

	disconnectedCallback() {
		this.root?.unmount();
	}
}

const ELEMENT_NAME = 'clarity-optical-lens-product-renderer';

if (!customElements.get(ELEMENT_NAME)) {
	customElements.define(ELEMENT_NAME, LensProductRendererElement);
}
