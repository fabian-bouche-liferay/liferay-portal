import {StrictMode} from 'react';
import {createRoot} from 'react-dom/client';

import ServicePlanDetails from './ServicePlanDetails.jsx';

class ServicePlanRendererElement extends HTMLElement {
	connectedCallback() {
		this.root = createRoot(this);

		this.root.render(
			<StrictMode>
				<ServicePlanDetails
					accountId={this.getAttribute('account-id')}
					channelId={this.getAttribute('channel-id')}
					productId={this.getAttribute('product-id')}
				/>
			</StrictMode>
		);
	}

	disconnectedCallback() {
		this.root?.unmount();
	}
}

const ELEMENT_NAME = 'clarity-service-plan-product-renderer';

if (!customElements.get(ELEMENT_NAME)) {
	customElements.define(ELEMENT_NAME, ServicePlanRendererElement);
}
