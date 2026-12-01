import { useCallback, useEffect, useMemo, useState } from 'react';
import { api } from './api.js';
import Header from './components/Header.jsx';
import Storefront from './components/Storefront.jsx';
import ProductModal from './components/ProductModal.jsx';
import CartDrawer from './components/CartDrawer.jsx';
import Manage from './components/Manage.jsx';

const CART_KEY = 'cloudcart.cart';

function loadCart() {
  try {
    return JSON.parse(localStorage.getItem(CART_KEY)) || {};
  } catch {
    return {};
  }
}

export default function App() {
  const [view, setView] = useState('shop');
  const [products, setProducts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [query, setQuery] = useState('');
  const [selected, setSelected] = useState(null);
  const [cartOpen, setCartOpen] = useState(false);
  const [cart, setCart] = useState(loadCart); // { productId: quantity }

  const refresh = useCallback(async () => {
    try {
      setProducts(await api.list());
      setError(null);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { refresh(); }, [refresh]);

  useEffect(() => {
    try { localStorage.setItem(CART_KEY, JSON.stringify(cart)); } catch { /* storage unavailable */ }
  }, [cart]);

  // Drop cart lines for products that no longer exist.
  const cartLines = useMemo(() => {
    const byId = Object.fromEntries(products.map((p) => [p.id, p]));
    return Object.entries(cart)
      .filter(([id]) => byId[id])
      .map(([id, qty]) => ({ product: byId[id], qty }));
  }, [cart, products]);

  const cartCount = cartLines.reduce((n, l) => n + l.qty, 0);

  const addToCart = (product, qty = 1) => {
    setCart((c) => {
      const next = Math.min((c[product.id] || 0) + qty, product.stock);
      return next > 0 ? { ...c, [product.id]: next } : c;
    });
  };

  const setQty = (id, qty) => {
    setCart((c) => {
      const { [id]: _, ...rest } = c;
      return qty > 0 ? { ...rest, [id]: qty } : rest;
    });
  };

  return (
    <div className="app">
      <Header
        view={view}
        onView={setView}
        query={query}
        onQuery={setQuery}
        cartCount={cartCount}
        onCart={() => setCartOpen(true)}
      />
      <main className="container">
        {error && (
          <div className="banner error">
            Could not reach the store API: {error}. Is the backend running (scripts/run-backend.sh)?
          </div>
        )}
        {view === 'shop' ? (
          <Storefront
            products={products}
            loading={loading}
            query={query}
            cart={cart}
            onOpen={setSelected}
            onAdd={addToCart}
          />
        ) : (
          <Manage products={products} onChanged={refresh} />
        )}
      </main>
      {selected && (
        <ProductModal
          product={selected}
          inCart={cart[selected.id] || 0}
          onAdd={(qty) => addToCart(selected, qty)}
          onClose={() => setSelected(null)}
        />
      )}
      <CartDrawer
        open={cartOpen}
        lines={cartLines}
        onQty={setQty}
        onClear={() => setCart({})}
        onClose={() => setCartOpen(false)}
      />
      <footer className="footer container">
        CloudCart demo · data in DynamoDB, images in S3 · running on AWS Emulator
      </footer>
    </div>
  );
}
