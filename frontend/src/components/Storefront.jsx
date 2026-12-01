import { useMemo, useState } from 'react';
import { money } from '../api.js';
import ProductImage from './ProductImage.jsx';

const SORTS = {
  featured: () => 0,
  'price-asc': (a, b) => a.price - b.price,
  'price-desc': (a, b) => b.price - a.price,
  name: (a, b) => a.name.localeCompare(b.name),
};

export default function Storefront({ products, loading, query, cart, onOpen, onAdd }) {
  const [category, setCategory] = useState('All');
  const [sort, setSort] = useState('featured');

  const categories = useMemo(
    () => ['All', ...[...new Set(products.map((p) => p.category))].sort()],
    [products],
  );

  const shown = useMemo(() => {
    const q = query.trim().toLowerCase();
    return products
      .filter((p) => category === 'All' || p.category === category)
      .filter((p) => !q || `${p.name} ${p.description ?? ''} ${p.category}`.toLowerCase().includes(q))
      .sort(SORTS[sort]);
  }, [products, category, query, sort]);

  return (
    <>
      <section className="hero">
        <h1>Gear for every desk, bag and shelf</h1>
        <p>Every product below lives in DynamoDB and every image in S3, all served by the AWS Emulator.</p>
      </section>

      <div className="toolbar">
        <div className="chips">
          {categories.map((c) => (
            <button key={c} className={c === category ? 'chip active' : 'chip'} onClick={() => setCategory(c)}>
              {c}
            </button>
          ))}
        </div>
        <select value={sort} onChange={(e) => setSort(e.target.value)} aria-label="Sort products">
          <option value="featured">Featured</option>
          <option value="price-asc">Price: low to high</option>
          <option value="price-desc">Price: high to low</option>
          <option value="name">Name</option>
        </select>
      </div>

      {loading ? (
        <p className="muted">Loading products…</p>
      ) : shown.length === 0 ? (
        <p className="muted">No products match.</p>
      ) : (
        <div className="grid">
          {shown.map((p) => {
            const inCart = cart[p.id] || 0;
            const soldOut = p.stock <= 0;
            const maxed = inCart >= p.stock;
            return (
              <article key={p.id} className="card">
                <button className="card-media" onClick={() => onOpen(p)} aria-label={`View ${p.name}`}>
                  <ProductImage product={p} />
                  {soldOut && <span className="tag sold">Sold out</span>}
                  {!soldOut && p.stock <= 10 && <span className="tag low">Only {p.stock} left</span>}
                </button>
                <div className="card-body">
                  <span className="card-cat">{p.category}</span>
                  <button className="card-title" onClick={() => onOpen(p)}>{p.name}</button>
                  <div className="card-foot">
                    <span className="price">{money(p.price)}</span>
                    <button className="btn small" disabled={soldOut || maxed} onClick={() => onAdd(p)}>
                      {soldOut ? 'Sold out' : maxed ? 'Max in cart' : 'Add to cart'}
                    </button>
                  </div>
                </div>
              </article>
            );
          })}
        </div>
      )}
    </>
  );
}
