import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { Empty, Loading, MatchRing, Notice, TypeTag, When } from '../components.jsx';
import { STATUS_LABEL, formatDate } from '../format.js';

const LANES = [
  { title: 'To do', statuses: ['SAVED', 'PLANNING'] },
  { title: 'Applied', statuses: ['APPLIED'] },
  { title: 'Interview', statuses: ['INTERVIEW'] },
  { title: 'Decided', statuses: ['ACCEPTED', 'DECLINED'] },
];

function Mini({ s, onChange, onRemove }) {
  const o = s.opportunity;
  const [notes, setNotes] = useState(s.notes || '');
  const [editing, setEditing] = useState(false);
  const saveNotes = async () => {
    setEditing(false);
    if (notes !== (s.notes || '')) await onChange(s, { notes });
  };
  return (
    <div className="mini">
      <TypeTag type={o.type} />
      <Link to={`/opportunities/${o.id}`}>{o.title}</Link>
      <small>
        {o.organization}
        {o.deadline && <> · closes {formatDate(o.deadline)}</>}
      </small>
      <div style={{ display: 'flex', alignItems: 'center', gap: 10, justifyContent: 'space-between' }}>
        <When daysLeft={o.daysLeft} deadline={o.deadline} />
        {o.match && <MatchRing match={o.match} />}
      </div>
      <select className="select" aria-label={`Status for ${o.title}`} value={s.status} onChange={(e) => onChange(s, { status: e.target.value })}>
        {Object.entries(STATUS_LABEL).map(([k, v]) => (
          <option key={k} value={k}>
            {v}
          </option>
        ))}
      </select>
      {editing ? (
        <textarea
          className="textarea"
          style={{ minHeight: 70 }}
          autoFocus
          value={notes}
          onChange={(e) => setNotes(e.target.value)}
          onBlur={saveNotes}
          aria-label="Notes"
        />
      ) : (
        <button className="link" style={{ textAlign: 'left' }} onClick={() => setEditing(true)}>
          {s.notes ? s.notes : 'Add a note'}
        </button>
      )}
      <button className="link" style={{ textAlign: 'left', color: 'var(--oxblood)' }} onClick={() => onRemove(s)}>
        Remove
      </button>
    </div>
  );
}

export default function Saved() {
  const [items, setItems] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    api
      .get('/saved')
      .then(setItems)
      .catch((e) => setError(e.message));
  }, []);

  const change = async (s, patch) => {
    try {
      const updated = await api.patch(`/saved/${s.opportunity.id}`, patch);
      setItems((list) => list.map((x) => (x.id === s.id ? updated : x)));
    } catch (e) {
      setError(e.message);
    }
  };
  const remove = async (s) => {
    try {
      await api.del(`/saved/${s.opportunity.id}`);
      setItems((list) => list.filter((x) => x.id !== s.id));
    } catch (e) {
      setError(e.message);
    }
  };

  return (
    <div className="wrap" style={{ paddingBottom: 72 }}>
      <div className="page-title">
        <h1>Saved and applications</h1>
        <p>Move each opportunity along as you go, and keep notes on what you still need to send.</p>
      </div>
      <div style={{ marginTop: 28 }}>
        <Notice>{error}</Notice>
        {!items && !error && <Loading />}
        {items && items.length === 0 && (
          <Empty
            title="Nothing saved yet"
            action={
              <Link to="/" className="btn">
                Browse opportunities
              </Link>
            }
          >
            Save an opportunity from its page and it will show up here, with reminders as the deadline gets close.
          </Empty>
        )}
        {items && items.length > 0 && (
          <div className="lanes">
            {LANES.map((lane) => {
              const inLane = items.filter((s) => lane.statuses.includes(s.status));
              return (
                <section key={lane.title} className="lane" aria-label={lane.title}>
                  <h3>
                    {lane.title} <span>{inLane.length}</span>
                  </h3>
                  {inLane.map((s) => (
                    <Mini key={s.id} s={s} onChange={change} onRemove={remove} />
                  ))}
                </section>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}
