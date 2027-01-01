const modules = [
  ['Sales', 'Invoices, quotations and customer accounts'],
  ['Purchasing', 'Suppliers and purchase orders'],
  ['Inventory', 'Items, stock movements and reorder levels'],
  ['Finance', 'Cash, banks, income and expenses'],
  ['People', 'Employees, attendance and payroll'],
  ['Assets & Operations', 'Business assets and project operations'],
  ['Reports', 'Financial, sales, stock and operational reports'],
  ['Administration', 'Users, roles, subscriptions and security'],
];

export default function HomePage() {
  return (
    <main className="workspace">
      <aside className="sidebar">
        <div className="brand"><span className="brand-mark">B</span><span>BizFlow</span></div>
        <p className="nav-caption">WORKSPACE</p>
        <a className="nav-link active" href="/">Overview</a>
        <a className="nav-link" href="#modules">Business modules</a>
        <a className="nav-link" href="#admin">Administration</a>
        <div className="sidebar-footer">Business workspace<br /><span>Secure ERP platform</span></div>
      </aside>
      <section className="content">
        <header className="topbar"><span>Workspace / Overview</span><span className="user-chip">B&nbsp; Business account</span></header>
        <div className="page-heading">
          <div><p className="eyebrow">BUSINESS OVERVIEW</p><h1>Good day.</h1><p className="muted">Your business workspace at a glance.</p></div>
          <span className="status">Platform foundation</span>
        </div>
        <section className="metric-grid" aria-label="Key metrics">
          <article className="metric"><span>Revenue</span><strong>—</strong><small>Connect business data to begin</small></article>
          <article className="metric"><span>Outstanding</span><strong>—</strong><small>Receivables summary</small></article>
          <article className="metric"><span>Open invoices</span><strong>—</strong><small>Sales activity</small></article>
          <article className="metric"><span>Stock alerts</span><strong>—</strong><small>Inventory status</small></article>
        </section>
        <div className="section-heading" id="modules"><div><h2>Business modules</h2><p className="muted">A unified view of your business operations.</p></div></div>
        <section className="module-grid">
          {modules.map(([name, description], index) => <article className="module-card" key={name}><span className="module-icon">{String(index + 1).padStart(2, '0')}</span><h3>{name}</h3><p>{description}</p><span className="module-arrow">Explore module ↗</span></article>)}
        </section>
        <footer id="admin">BizFlow ERP · Secure business workspace</footer>
      </section>
    </main>
  );
}
