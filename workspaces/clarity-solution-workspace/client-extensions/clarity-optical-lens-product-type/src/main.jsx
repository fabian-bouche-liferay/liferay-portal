import {StrictMode} from 'react';
import {createRoot} from 'react-dom/client';

import LensSpecificationEditor from './LensSpecificationEditor.jsx';

class LensProductEditorElement extends HTMLElement {
	connectedCallback() {
		this.root = createRoot(this);

		this.root.render(
			<StrictMode>
				<LensSpecificationEditor
					productId={this.getAttribute('product-id')}
				/>
			</StrictMode>
		);
	}

	disconnectedCallback() {
		this.root?.unmount();
	}
}

const ELEMENT_NAME = 'clarity-optical-lens-product-editor';

if (!customElements.get(ELEMENT_NAME)) {
	customElements.define(ELEMENT_NAME, LensProductEditorElement);
}
