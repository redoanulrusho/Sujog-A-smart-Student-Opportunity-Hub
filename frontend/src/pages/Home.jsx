import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { api } from '../api.js';
import { Empty, Loading, Notice, OpportunityRow } from '../components.jsx';
import { TYPE_LABEL } from '../format.js';

const TYPES = ['SCHOLARSHIP', 'INTERNSHIP', 'FELLOWSHIP', 'OPEN_SOURCE'];

export default function Home() {
  const [params, setParams] = useSearchParams();
  const q = params.get('q') || '';
  const type = params.get('type') || '';
  const page = Number(params.get('page') || 0);

  const [draft, setDraft] = useState(q);
  const [result, setResult] = useState(null);
  const [soon, setSoon] = useState([]);
  const [overview, setOverview] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => setDraft(q), [q]);

  useEffect(() => {
    api.get('/opportunities/closing-soon', { limit: 5 }).then(setSoon).catch(() => {});
    api.get('/meta/overview').then(setOverview).catch(() => {});
  }, []);

  useEffect(() => {
    let live = true;
    setResult(null);
    setError('');
    api
      .get('/opportunities', { q, type, page, size: 8 })
      .then((r) => live && setResult(r))
      .catch((e) => live && setError(e.message));
    return () => {
      live = false;
    };
  }, [q, type, page]);

  const update = (next) => {
    const merged = { q, type, page: 0, ...next };
    const out = {};
    Object.entries(merged).forEach(([k, v]) => {
      if (v && v !== 0 && v !== '0') out[k] = String(v);
    });
    setParams(out);
  };

  const submit = (e) => {
    e.preventDefault();
    update({ q: draft.trim() });
  };

  return (
    <>
      <section className="hero">
        <div className="wrap">
          <div>
            <h1>
              The chance you need, <em>before it closes.</em>
            </h1>
            <p className="lede">
              Scholarships, internships, fellowships and beginner-friendly open-source issues, checked against your
              profile so you know where you stand before you apply.
            </p>
            <form className="searchbar" onSubmit={submit} role="search">
              <label className="sr-only" htmlFor="q">
                Search opportunities
              </label>
              <input
                id="q"
                value={draft}
                onChange={(e) => setDraft(e.target.value)}
                placeholder="Search in English or বাংলায়"
                autoComplete="off"
              />
              <button className="btn brass" type="submit">
                Search
              </button>
            </form>
            <p className="hero-note">
              {overview
                ? `${overview.open} open now, ${overview.closingThisWeek} closing this week.`
                : 'Search covers titles, organisations and requirements.'}
            </p>
          </div>

          <aside className="ledger" aria-label="Closing soon">
            <div className="ledger-head">
              <h2>Closing soon</h2>
              <span>next 30 days</span>
            </div>
            {soon.length === 0 && <p className="ledger-empty">No deadlines in the next 30 days.</p>}
            {soon.map((o) => (
              <Link key={o.id} to={`/opportunities/${o.id}`}>
                <b>{o.title}</b>
                <small>{o.organization}</small>
                <span className={`days${o.daysLeft <= 3 ? ' urgent' : ''}`}>
                  {o.daysLeft}
                  <i>{o.daysLeft === 1 ? 'day' : 'days'}</i>
                </span>
              </Link>
            ))}
          </aside>
        </div>
      </section>

      <section className="section">
        <div className="wrap">
          <div className="filters" role="group" aria-label="Filter by type">
            <button className={`chip${type === '' ? ' on' : ''}`} onClick={() => update({ type: '' })}>
              All
              {overview && <small>{overview.open}</small>}
            </button>
            {TYPES.map((t) => (
              <button key={t} className={`chip${type === t ? ' on' : ''}`} onClick={() => update({ type: t })}>
                {TYPE_LABEL[t]}
                {overview && <small>{overview.byType?.[t] ?? 0}</small>}
              </button>
            ))}
            {result && (
              <span className="results-meta">
                {result.totalElements} {result.totalElements === 1 ? 'result' : 'results'}
                {q && <> for “{q}”</>}
              </span>
            )}
          </div>

          <Notice>{error}</Notice>
          {!result && !error && <Loading text="Finding opportunities" />}
          {result && result.content.length === 0 && (
            <Empty
              title="Nothing matches yet"
              action={
                <button className="btn ghost" onClick={() => update({ q: '', type: '' })}>
                  Clear search
                </button>
              }
            >
              Try a shorter search, another spelling, or a different type of opportunity.
            </Empty>
          )}
          {result && result.content.length > 0 && (
            <div className="rows">
              {result.content.map((o) => (
                <OpportunityRow key={o.id} o={o} />
              ))}
            </div>
          )}

          {result && result.totalPages > 1 && (
            <nav className="pager" aria-label="Pages">
              <button className="btn ghost small" disabled={page === 0} onClick={() => setParams({ q, type, page: String(page - 1) })}>
                Previous
              </button>
              <span>
                Page {page + 1} of {result.totalPages}
              </span>
              <button
                className="btn ghost small"
                disabled={page + 1 >= result.totalPages}
                onClick={() => setParams({ q, type, page: String(page + 1) })}
              >
                Next
              </button>
            </nav>
          )}
        </div>
      </section>
    </>
  );
}
