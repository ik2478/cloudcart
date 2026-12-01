import { useEffect, useState } from 'react';
import { money } from '../api.js';
import ProductImage from './ProductImage.jsx';

export default function ProductModal({ product, inCart, onAdd, onClose }) {
  const available = Math.max(product.stock - inCart, 0);
  const [qty, setQty] = useState(available > 0 ? 1 : 0);

  useEffect(() => {
    const onKey = (e) => e.key === 'Escape' && onClose();
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);

  return (
    <div className="overlay" onClick={onClose}>
      <div className="modal" role="dialog" aria-modal="true" aria-label={product.name} onClick={(e) => e.stopPropagation()}>
        <button className="close" onClick={onClose} aria-label="Close">×</button>
        <ProductImage product={product} className="modal-img" />
        <div className="modal-body">
          <span className="card-cat">{product.category}</span>
          <h2>{product.name}</h2>
          <p className="price big">{money(product.price)}</p>
          <p>{product.description || 'No description yet.'}</p>
          <p className="muted">
            {product.stock > 0 ? `${product.stock} in stock` : 'Out of stock'}
            {inCart > 0 && ` · ${inCart} in your cart`}
          </p>
          <div className="buy-row">
            <input
              type="number"
              min={1}
              max={available}
              value={qty}
              disabled={available === 0}
              onChange={(e) => setQty(Math.max(1, Math.min(available, Number(e.target.value) || 1)))}
              aria-label="Quantity"
            />
            <button
              className="btn"
              disabled={available === 0}
              onClick={() => { onAdd(qty); onClose(); }}
            >
              Add to cart
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
