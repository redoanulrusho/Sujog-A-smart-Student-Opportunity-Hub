import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { LEVEL_LABEL, TYPE_LABEL, deadlineText, formatDate, urgency } from './format.js';

export function TypeTag({ type }) {
  return <span className={`tag type-${type}`}>{TYPE_LABEL[type] || type}</span>;
}

export function MatchRing({ match, large }) {
  if (!match) return null;
  return (
    <div
      className={`ring ${match.band}${large ? ' lg' : ''}`}
      style={{ '--p': match.score }}
      role="img"
      aria-label={`${match.score} percent match`}
    >
      <span>{match.score}</span>
    </div>
  );
}

export function When({ daysLeft, deadline }) {
  return (
    <span className={`when ${urgency(daysLeft)}`} title={deadline ? formatDate(deadline) : undefined}>
      {deadlineText(daysLeft)}
    </span>
  );
}

export function OpportunityRow({ o }) {
  const m = o.match;
  return (
    <Link to={`/opportunities/${o.id}`} className="row">
      <div>
        <TypeTag type={o.type} />
        <h3>{o.title}</h3>
        <p className="org">{o.organization}</p>
        {o.description && <p className="excerpt">{o.description}</p>}
        <div className="row-meta">
          <When daysLeft={o.daysLeft} deadline={o.deadline} />
          {o.deadline && <span>{formatDate(o.deadline)}</span>}
          {o.location && <span>{o.location}</span>}
          {o.savedStatus && <span className="tag">Saved</span>}
        </div>
      </div>
      <div className="row-side">
        {m ? (
          <>
            <MatchRing match={m} />
            <span className={`fit${m.eligible ? '' : ' no'}`}>{m.eligible ? 'Fits your profile' : 'Not eligible yet'}</span>
          </>
        ) : (
          <span />
        )}
      </div>
    </Link>
  );
}

export function Checklist({ items }) {
  const glyph = { MET: '✓', UNMET: '✕', UNKNOWN: '?' };
  return (
    <ul className="checks">
      {items.map((c, i) => (
        <li key={i}>
          <span className={`mark ${c.status}`} aria-hidden="true">
            {glyph[c.status]}
          </span>
          <span>
            <span className="sr-only">{c.status === 'MET' ? 'Met: ' : c.status === 'UNMET' ? 'Not met: ' : 'Unknown: '}</span>
            {c.label}
            {c.detail && <small>{c.detail}</small>}
          </span>
        </li>
      ))}
    </ul>
  );
}

export function LevelText({ levels }) {
  if (!levels || levels.length === 0) return 'All levels';
  return levels.map((l) => LEVEL_LABEL[l] || l).join(', ');
}

export function Notice({ kind = 'error', children }) {
  if (!children) return null;
  return (
    <div className={`notice ${kind}`} role={kind === 'error' ? 'alert' : 'status'}>
      {children}
    </div>
  );
}

export function Field({ label, hint, error, children, htmlFor }) {
  return (
    <div className="field">
      {label && <label htmlFor={htmlFor}>{label}</label>}
      {children}
      {hint && !error && <span className="hint">{hint}</span>}
      {error && <span className="err">{error}</span>}
    </div>
  );
}

export function Loading({ text = 'Loading' }) {
  return <div className="loading">{text}…</div>;
}

export function Empty({ title, children, action }) {
  return (
    <div className="empty">
      <h3>{title}</h3>
      <p>{children}</p>
      {action}
    </div>
  );
}

export function useToast() {
  const [message, setMessage] = useState('');
  const timer = useRef();
  useEffect(() => () => clearTimeout(timer.current), []);
  const show = (text) => {
    setMessage(text);
    clearTimeout(timer.current);
    timer.current = setTimeout(() => setMessage(''), 2800);
  };
  const node = message ? (
    <div className="toast" role="status">
      {message}
    </div>
  ) : null;
  return [show, node];
}
