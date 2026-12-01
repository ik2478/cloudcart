async function request(path, options = {}) {
  const res = await fetch(path, options);
  if (res.status === 204) return null;
  const body = await res.json().catch(() => null);
  if (!res.ok) throw new Error(body?.error || `Request failed (${res.status})`);
  return body;
}

const json = (method, data) => ({
  method,
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify(data),
});

export const api = {
  list: () => request('/api/products'),
  create: (data) => request('/api/products', json('POST', data)),
  update: (id, data) => request(`/api/products/${id}`, json('PUT', data)),
  remove: (id) => request(`/api/products/${id}`, { method: 'DELETE' }),
  uploadImage: (id, file) => {
    const form = new FormData();
    form.append('file', file);
    return request(`/api/products/${id}/image`, { method: 'POST', body: form });
  },
};

export const money = (n) =>
  new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(Number(n) || 0);
