import {StrictMode} from 'react';
import {createRoot} from 'react-dom/client';

import ServicePlanEditor from './ServicePlanEditor.jsx';

class ServicePlanEditorElement extends HTMLElement {
	connectedCallback() {
		this.root = createRoot(this);

		this.root.render(
			<StrictMode>
				<ServicePlanEditor productId={this.getAttribute('product-id')} />
			</StrictMode>
		);
	}

	disconnectedCallback() {
		this.root?.unmount();
	}
}

const ELEMENT_NAME = 'clarity-service-plan-product-editor';

if (!customElements.get(ELEMENT_NAME)) {
	customElements.define(ELEMENT_NAME, ServicePlanEditorElement);
}
