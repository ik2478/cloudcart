import { useState } from 'react';
import { money } from '../api.js';
import ProductImage from './ProductImage.jsx';

export default function CartDrawer({ open, lines, onQty, onClear, onClose }) {
  const [ordered, setOrdered] = useState(false);
  const total = lines.reduce((sum, l) => sum + l.qty * Number(l.product.price), 0);

  const checkout = () => {
    onClear();
    setOrdered(true);
  };

  return (
    <>
      <div className={open ? 'scrim show' : 'scrim'} onClick={onClose} />
      <aside className={open ? 'drawer open' : 'drawer'} aria-hidden={!open}>
        <div className="drawer-head">
          <h2>Your cart</h2>
          <button className="close" onClick={() => { setOrdered(false); onClose(); }} aria-label="Close cart">×</button>
        </div>
        {ordered ? (
          <p className="banner ok">Thanks! This is a demo, so no order was placed.</p>
        ) : lines.length === 0 ? (
          <p className="muted">Your cart is empty.</p>
        ) : (
          <>
            <ul className="lines">
              {lines.map(({ product, qty }) => (
                <li key={product.id} className="line">
                  <ProductImage product={product} className="line-img" />
                  <div className="line-info">
                    <strong>{product.name}</strong>
                    <span className="muted">{money(product.price)} each</span>
                    <div className="qty">
                      <button onClick={() => onQty(product.id, qty - 1)} aria-label="Decrease">−</button>
                      <span>{qty}</span>
                      <button
                        onClick={() => onQty(product.id, qty + 1)}
                        disabled={qty >= product.stock}
                        aria-label="Increase"
                      >+</button>
                      <button className="link" onClick={() => onQty(product.id, 0)}>Remove</button>
                    </div>
                  </div>
                  <span className="line-total">{money(qty * product.price)}</span>
                </li>
              ))}
            </ul>
            <div className="drawer-foot">
              <div className="total"><span>Total</span><strong>{money(total)}</strong></div>
              <button className="btn wide" onClick={checkout}>Checkout</button>
            </div>
          </>
        )}
      </aside>
    </>
  );
}
