import { useState } from 'react';
import { api, money } from '../api.js';
import ProductImage from './ProductImage.jsx';

const EMPTY = { name: '', description: '', category: '', price: '', stock: '' };
const ACCEPT = 'image/png,image/jpeg,image/gif,image/webp,image/svg+xml';

export default function Manage({ products, onChanged }) {
  const [form, setForm] = useState(EMPTY);
  const [editingId, setEditingId] = useState(null);
  const [file, setFile] = useState(null);
  const [fileKey, setFileKey] = useState(0); // resets the file input
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState(null);
  const [confirmId, setConfirmId] = useState(null);

  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));

  const reset = () => {
    setForm(EMPTY);
    setEditingId(null);
    setFile(null);
    setFileKey((k) => k + 1);
  };

  const run = async (fn, okText) => {
    setBusy(true);
    setMessage(null);
    try {
      await fn();
      setMessage({ ok: true, text: okText });
      await onChanged();
    } catch (e) {
      setMessage({ ok: false, text: e.message });
    } finally {
      setBusy(false);
    }
  };

  const submit = (e) => {
    e.preventDefault();
    const data = {
      name: form.name,
      description: form.description,
      category: form.category,
      price: form.price === '' ? null : Number(form.price),
      stock: form.stock === '' ? null : Number(form.stock),
    };
    run(async () => {
      const saved = editingId ? await api.update(editingId, data) : await api.create(data);
      if (file) await api.uploadImage(saved.id, file);
      reset();
    }, editingId ? 'Product updated.' : 'Product added.');
  };

  const edit = (p) => {
    setEditingId(p.id);
    setForm({
      name: p.name, description: p.description ?? '', category: p.category,
      price: String(p.price), stock: String(p.stock),
    });
    setFile(null);
    setFileKey((k) => k + 1);
    setMessage(null);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  const remove = (id) => {
    setConfirmId(null);
    run(async () => {
      await api.remove(id);
      if (editingId === id) reset();
    }, 'Product deleted (item removed from DynamoDB, image from S3).');
  };

  const categories = [...new Set(products.map((p) => p.category))].sort();

  return (
    <div className="manage">
      <form className="panel" onSubmit={submit}>
        <h2>{editingId ? 'Edit product' : 'Add a product'}</h2>
        <div className="fields">
          <label>Name<input value={form.name} onChange={set('name')} required maxLength={120} /></label>
          <label>
            Category
            <input value={form.category} onChange={set('category')} required maxLength={60} list="categories" />
            <datalist id="categories">{categories.map((c) => <option key={c} value={c} />)}</datalist>
          </label>
          <label>Price (USD)<input type="number" min="0" step="0.01" value={form.price} onChange={set('price')} required /></label>
          <label>Stock<input type="number" min="0" step="1" value={form.stock} onChange={set('stock')} required /></label>
          <label className="span2">Description<textarea rows={3} value={form.description} onChange={set('description')} maxLength={2000} /></label>
          <label className="span2">
            Image {editingId && <span className="muted">(leave empty to keep the current one)</span>}
            <input key={fileKey} type="file" accept={ACCEPT} onChange={(e) => setFile(e.target.files[0] ?? null)} />
          </label>
        </div>
        <div className="form-actions">
          <button className="btn" disabled={busy}>{busy ? 'Saving…' : editingId ? 'Save changes' : 'Add product'}</button>
          {editingId && <button type="button" className="btn ghost" onClick={reset} disabled={busy}>Cancel</button>}
        </div>
        {message && <p className={message.ok ? 'banner ok' : 'banner error'}>{message.text}</p>}
      </form>

      <div className="panel">
        <h2>Catalog ({products.length})</h2>
        <table className="table">
          <thead>
            <tr><th></th><th>Name</th><th>Category</th><th>Price</th><th>Stock</th><th></th></tr>
          </thead>
          <tbody>
            {products.map((p) => (
              <tr key={p.id}>
                <td><ProductImage product={p} className="thumb" /></td>
                <td>{p.name}</td>
                <td>{p.category}</td>
                <td>{money(p.price)}</td>
                <td>{p.stock}</td>
                <td className="row-actions">
                  {confirmId === p.id ? (
                    <>
                      <button className="btn small danger" onClick={() => remove(p.id)} disabled={busy}>Confirm</button>
                      <button className="btn small ghost" onClick={() => setConfirmId(null)}>Keep</button>
                    </>
                  ) : (
                    <>
                      <button className="btn small ghost" onClick={() => edit(p)}>Edit</button>
                      <button className="btn small ghost" onClick={() => setConfirmId(p.id)}>Delete</button>
                    </>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
