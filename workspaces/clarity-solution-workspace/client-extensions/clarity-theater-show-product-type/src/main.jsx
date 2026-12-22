import {StrictMode} from 'react';
import {createRoot} from 'react-dom/client';

import SeatingPlanEditor from './SeatingPlanEditor.jsx';

class SeatingPlanEditorElement extends HTMLElement {
	connectedCallback() {
		if (!this.root) {
			this.root = createRoot(this);
		}

		this.root.render(
			<StrictMode>
				<SeatingPlanEditor productId={this.getAttribute('product-id')} />
			</StrictMode>
		);
	}

	disconnectedCallback() {
		this.root?.unmount();
		this.root = null;
	}
}

const ELEMENT_NAME = 'clarity-theater-seating-plan-editor';

if (!customElements.get(ELEMENT_NAME)) {
	customElements.define(ELEMENT_NAME, SeatingPlanEditorElement);
}
