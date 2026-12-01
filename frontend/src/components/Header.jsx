export default function Header({ view, onView, query, onQuery, cartCount, onCart }) {
  return (
    <header className="header">
      <div className="container header-row">
        <button className="logo" onClick={() => onView('shop')}>
          <span className="logo-mark">◆</span> CloudCart
        </button>
        {view === 'shop' && (
          <input
            className="search"
            type="search"
            placeholder="Search products…"
            value={query}
            onChange={(e) => onQuery(e.target.value)}
          />
        )}
        <nav className="nav">
          <button className={view === 'shop' ? 'tab active' : 'tab'} onClick={() => onView('shop')}>
            Shop
          </button>
          <button className={view === 'manage' ? 'tab active' : 'tab'} onClick={() => onView('manage')}>
            Manage
          </button>
          <button className="cart-btn" onClick={onCart} aria-label={`Cart, ${cartCount} items`}>
            Cart {cartCount > 0 && <span className="badge">{cartCount}</span>}
          </button>
        </nav>
      </div>
    </header>
  );
}
