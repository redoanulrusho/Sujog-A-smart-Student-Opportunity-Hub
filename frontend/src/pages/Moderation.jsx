import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { Empty, Loading, Notice, TypeTag, useToast } from '../components.jsx';
import { ACTION_LABEL, MODERATION_LABEL, formatDate } from '../format.js';

const STAGES = ['SUBMITTED', 'VERIFIED', 'PUBLISHED', 'EXPIRED'];

function Flow({ status }) {
  return (
    <div className="flow" aria-label={`Stage: ${MODERATION_LABEL[status]}`}>
      {STAGES.map((s, i) => (
        <span key={s} style={{ display: 'contents' }}>
          {i > 0 && <span aria-hidden="true">→</span>}
          <span className={`step${s === status ? ' now' : ''}`}>{MODERATION_LABEL[s]}</span>
        </span>
      ))}
    </div>
  );
}

export default function Moderation() {
  const [status, setStatus] = useState('SUBMITTED');
  const [page, setPage] = useState(0);
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [toast, toastNode] = useToast();

  const load = useCallback(() => {
    setError('');
    api
      .get('/moderation', { status, page, size: 10 })
      .then(setData)
      .catch((e) => setError(e.message));
  }, [status, page]);

  useEffect(() => {
    setData(null);
    load();
  }, [load]);

  const act = async (o, action) => {
    try {
      await api.post(`/moderation/${o.id}/transition`, { action });
      toast(`${o.title}: ${action === 'VERIFY' ? 'verified' : action === 'PUBLISH' ? 'published' : 'closed'}`);
      load();
    } catch (e) {
      toast(e.message);
    }
  };

  return (
    <div className="wrap" style={{ paddingBottom: 72 }}>
      <div className="page-title">
        <h1>Moderation</h1>
        <p>Check the source and details, verify, then publish. Students only ever see published listings.</p>
      </div>
      <div className="tabs" style={{ marginTop: 28 }} role="tablist">
        {STAGES.map((s) => (
          <button
            key={s}
            role="tab"
            aria-selected={status === s}
            className={status === s ? 'on' : ''}
            onClick={() => {
              setStatus(s);
              setPage(0);
            }}
          >
            {MODERATION_LABEL[s]}
          </button>
        ))}
      </div>
      <Notice>{error}</Notice>
      {!data && !error && <Loading />}
      {data && data.content.length === 0 && (
        <Empty title="Nothing here">No {MODERATION_LABEL[status].toLowerCase()} listings right now.</Empty>
      )}
      {data && data.content.length > 0 && (
        <div className="rows">
          {data.content.map((o) => (
            <div key={o.id} className="row">
              <div>
                <TypeTag type={o.type} />
                <h3>
                  <Link to={`/opportunities/${o.id}`}>{o.title}</Link>
                </h3>
                <p className="org">{o.organization}</p>
                <div className="row-meta">
                  {o.deadline && <span>Closes {formatDate(o.deadline)}</span>}
                  <span>
                    Via {o.source === 'OCR' ? 'scanned notice' : o.source === 'GITHUB' ? 'GitHub import' : 'manual entry'}
                    {o.createdByName && <> by {o.createdByName}</>}
                  </span>
                  {o.applyUrl && (
                    <a href={o.applyUrl} target="_blank" rel="noopener noreferrer" className="link">
                      Check the source
                    </a>
                  )}
                </div>
                <div style={{ marginTop: 14 }}>
                  <Flow status={o.status} />
                </div>
              </div>
              <div className="row-side" style={{ alignContent: 'start' }}>
                {o.allowedActions.map((a) => (
                  <button key={a} className={`btn small ${a === 'EXPIRE' ? 'danger' : ''}`} onClick={() => act(o, a)}>
                    {ACTION_LABEL[a]}
                  </button>
                ))}
              </div>
            </div>
          ))}
        </div>
      )}
      {data && data.totalPages > 1 && (
        <nav className="pager" aria-label="Pages">
          <button className="btn ghost small" disabled={page === 0} onClick={() => setPage(page - 1)}>
            Previous
          </button>
          <span>
            Page {page + 1} of {data.totalPages}
          </span>
          <button className="btn ghost small" disabled={page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>
            Next
          </button>
        </nav>
      )}
      {toastNode}
    </div>
  );
}
