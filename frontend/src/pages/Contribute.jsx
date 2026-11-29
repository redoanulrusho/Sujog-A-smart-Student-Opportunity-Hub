import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';
import { Field, Notice, TypeTag } from '../components.jsx';
import { LEVEL_LABEL, MODERATION_LABEL, TYPE_LABEL, formatDate, splitList } from '../format.js';

const EMPTY = {
  title: '',
  organization: '',
  type: 'SCHOLARSHIP',
  description: '',
  applyUrl: '',
  location: '',
  deadline: '',
  tags: '',
  levels: [],
  departments: '',
  requiredSkills: '',
  minCgpa: '',
  eligibilityNotes: '',
  source: 'MANUAL',
};

function fromDraft(d) {
  return {
    title: d.title || '',
    organization: d.organization || '',
    type: d.type || 'SCHOLARSHIP',
    description: d.description || '',
    applyUrl: d.applyUrl || '',
    location: d.location || '',
    deadline: d.deadline || '',
    tags: (d.tags || []).join(', '),
    levels: d.levels || [],
    departments: (d.departments || []).join(', '),
    requiredSkills: (d.requiredSkills || []).join(', '),
    minCgpa: d.minCgpa ?? '',
    eligibilityNotes: d.eligibilityNotes || '',
    source: d.source === 'OCR' ? 'OCR' : 'MANUAL',
  };
}

function OpportunityForm({ initial, detected = {}, warnings = [], onDone }) {
  const [f, setF] = useState(initial);
  const [error, setError] = useState('');
  const [fields, setFields] = useState({});
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });
  const flag = (k) => (k in detected && !detected[k] ? ' review-flag' : '');
  const toggleLevel = (l) =>
    setF({ ...f, levels: f.levels.includes(l) ? f.levels.filter((x) => x !== l) : [...f.levels, l] });

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    setFields({});
    try {
      const created = await api.post('/opportunities', {
        title: f.title,
        organization: f.organization,
        type: f.type,
        description: f.description,
        applyUrl: f.applyUrl,
        location: f.location,
        deadline: f.deadline || null,
        tags: splitList(f.tags),
        levels: f.levels,
        departments: splitList(f.departments),
        requiredSkills: splitList(f.requiredSkills),
        minCgpa: f.minCgpa === '' ? null : Number(f.minCgpa),
        eligibilityNotes: f.eligibilityNotes,
        source: f.source,
      });
      onDone(created);
    } catch (err) {
      setError(err.message);
      setFields(err.fields);
    } finally {
      setBusy(false);
    }
  };

  return (
    <form className="card" onSubmit={submit}>
      {warnings.length > 0 && (
        <Notice kind="warn">
          <b>Please check before you submit.</b>
          <ul style={{ margin: '6px 0 0', paddingLeft: 18 }}>
            {warnings.map((w) => (
              <li key={w}>{w}</li>
            ))}
          </ul>
        </Notice>
      )}
      <Notice>{error}</Notice>
      <Field label="Title" htmlFor="title" error={fields.title}>
        <input id="title" required className={`input${flag('title')}`} value={f.title} onChange={set('title')} />
      </Field>
      <div className="grid-2">
        <Field label="Organisation" htmlFor="organization" error={fields.organization}>
          <input id="organization" required className={`input${flag('organization')}`} value={f.organization} onChange={set('organization')} />
        </Field>
        <Field label="Type" htmlFor="type">
          <select id="type" className={`select${flag('type')}`} value={f.type} onChange={set('type')}>
            {Object.entries(TYPE_LABEL).map(([k, v]) => (
              <option key={k} value={k}>
                {v}
              </option>
            ))}
          </select>
        </Field>
      </div>
      <div className="grid-2">
        <Field label="Closing date" htmlFor="deadline" hint="Leave empty if there is no fixed date">
          <input id="deadline" type="date" className={`input${flag('deadline')}`} value={f.deadline} onChange={set('deadline')} />
        </Field>
        <Field label="Location" htmlFor="location">
          <input id="location" className="input" value={f.location} onChange={set('location')} />
        </Field>
      </div>
      <Field label="Apply link" htmlFor="applyUrl" error={fields.applyUrl}>
        <input id="applyUrl" type="url" className={`input${flag('applyUrl')}`} value={f.applyUrl} onChange={set('applyUrl')} placeholder="https://" />
      </Field>
      <Field label="Description" htmlFor="description">
        <textarea id="description" className="textarea" value={f.description} onChange={set('description')} />
      </Field>
      <Field label="Eligibility" htmlFor="eligibility" hint="One requirement per line">
        <textarea id="eligibility" className={`textarea${flag('eligibility')}`} value={f.eligibilityNotes} onChange={set('eligibilityNotes')} />
      </Field>
      <div className="field">
        <span className="label">Open to levels of study</span>
        <div className="pills">
          {Object.entries(LEVEL_LABEL).map(([k, v]) => (
            <label key={k} className={`chip${f.levels.includes(k) ? ' on' : ''}`} style={{ cursor: 'pointer' }}>
              <input type="checkbox" className="sr-only" checked={f.levels.includes(k)} onChange={() => toggleLevel(k)} />
              {v}
            </label>
          ))}
        </div>
        <span className="hint">Leave all unselected if every level can apply.</span>
      </div>
      <div className="grid-2">
        <Field label="Departments" htmlFor="departments" hint="Comma separated. Empty means any.">
          <input id="departments" className={`input${flag('departments')}`} value={f.departments} onChange={set('departments')} />
        </Field>
        <Field label="Minimum CGPA" htmlFor="minCgpa" error={fields.minCgpa}>
          <input id="minCgpa" type="number" step="0.01" min="0" max="5" className={`input${flag('minCgpa')}`} value={f.minCgpa} onChange={set('minCgpa')} />
        </Field>
      </div>
      <div className="grid-2">
        <Field label="Skills asked for" htmlFor="skills" hint="Comma separated">
          <input id="skills" className={`input${flag('requiredSkills')}`} value={f.requiredSkills} onChange={set('requiredSkills')} />
        </Field>
        <Field label="Tags" htmlFor="tags" hint="Comma separated">
          <input id="tags" className="input" value={f.tags} onChange={set('tags')} />
        </Field>
      </div>
      <button className="btn" disabled={busy}>
        {busy ? 'Submitting…' : 'Submit for review'}
      </button>
    </form>
  );
}

function ScanTab({ onCreated }) {
  const [draft, setDraft] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [over, setOver] = useState(false);
  const input = useRef(null);

  const read = async (file) => {
    if (!file) return;
    setBusy(true);
    setError('');
    setDraft(null);
    try {
      setDraft(await api.upload('/opportunities/ocr', file));
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  };

  if (draft) {
    return (
      <>
        <Notice kind="ok">
          Details were read from your file. Fields outlined in gold were guessed or not found, so check them first.
        </Notice>
        <OpportunityForm initial={fromDraft(draft)} detected={draft.detected} warnings={draft.warnings} onDone={onCreated} />
        <details style={{ marginTop: 18 }}>
          <summary style={{ cursor: 'pointer' }}>Show the text that was read</summary>
          <pre style={{ whiteSpace: 'pre-wrap', fontFamily: 'var(--sans)', color: 'var(--ink-soft)', background: 'var(--paper)', padding: 16, border: '1px solid var(--line)', borderRadius: 4 }}>{draft.rawText}</pre>
        </details>
        <button className="link" style={{ marginTop: 14 }} onClick={() => setDraft(null)}>
          Upload a different file
        </button>
      </>
    );
  }

  return (
    <>
      <Notice>{error}</Notice>
      <div
        className={`drop${over ? ' over' : ''}`}
        onDragOver={(e) => {
          e.preventDefault();
          setOver(true);
        }}
        onDragLeave={() => setOver(false)}
        onDrop={(e) => {
          e.preventDefault();
          setOver(false);
          read(e.dataTransfer.files?.[0]);
        }}
      >
        <button className="btn" disabled={busy} onClick={() => input.current?.click()}>
          {busy ? 'Reading the notice…' : 'Choose a photo or scan'}
        </button>
        <p>or drop it here. PNG, JPG, TIFF or WebP up to 8 MB, in Bangla, English or both.</p>
        <input ref={input} type="file" accept="image/png,image/jpeg,image/tiff,image/webp,.txt" hidden onChange={(e) => read(e.target.files?.[0])} />
      </div>
      <p style={{ color: 'var(--muted)', fontSize: 14.5, marginTop: 14 }}>
        Sujog reads the title, closing date and eligibility, then lets you correct anything before it goes to a moderator.
      </p>
    </>
  );
}

function GithubTab({ onImported }) {
  const [mode, setMode] = useState('repo');
  const [value, setValue] = useState('');
  const [error, setError] = useState('');
  const [result, setResult] = useState(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    setResult(null);
    try {
      const r = await api.post('/opportunities/github/import', mode === 'repo' ? { repo: value, limit: 10 } : { language: value, limit: 10 });
      setResult(r);
      onImported();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <form className="card" onSubmit={submit}>
      <Notice>{error}</Notice>
      <div className="tabs" role="tablist" style={{ marginBottom: 20 }}>
        <button type="button" className={mode === 'repo' ? 'on' : ''} onClick={() => setMode('repo')}>
          One repository
        </button>
        <button type="button" className={mode === 'language' ? 'on' : ''} onClick={() => setMode('language')}>
          By language
        </button>
      </div>
      <Field
        label={mode === 'repo' ? 'Repository' : 'Programming language'}
        htmlFor="gh"
        hint={mode === 'repo' ? 'Use owner/name, for example spring-projects/spring-boot' : 'For example java, python or typescript'}
      >
        <input id="gh" className="input" required value={value} onChange={(e) => setValue(e.target.value)} />
      </Field>
      <button className="btn" disabled={busy}>
        {busy ? 'Importing…' : 'Import good first issues'}
      </button>
      {result && (
        <div style={{ marginTop: 20 }}>
          <Notice kind="ok">
            {result.created.length} imported for review{result.skipped > 0 && `, ${result.skipped} already on Sujog`}.
          </Notice>
          {result.created.map((o) => (
            <p key={o.id} style={{ padding: '6px 0' }}>
              {o.title} <small style={{ color: 'var(--muted)' }}>· {o.organization}</small>
            </p>
          ))}
        </div>
      )}
    </form>
  );
}

function Mine({ refreshKey }) {
  const [items, setItems] = useState(null);
  useEffect(() => {
    api.get('/opportunities/mine').then(setItems).catch(() => setItems([]));
  }, [refreshKey]);
  if (!items || items.length === 0) return null;
  return (
    <section style={{ marginTop: 56 }}>
      <h2 style={{ fontSize: 30, marginBottom: 16 }}>Your submissions</h2>
      <div className="scroll-x">
        <table className="table">
          <thead>
            <tr>
              <th>Title</th>
              <th>Type</th>
              <th>Closes</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            {items.map((o) => (
              <tr key={o.id}>
                <td>
                  <Link to={`/opportunities/${o.id}`} className="link">
                    {o.title}
                  </Link>
                </td>
                <td>
                  <TypeTag type={o.type} />
                </td>
                <td>{o.deadline ? formatDate(o.deadline) : '—'}</td>
                <td>{MODERATION_LABEL[o.status]}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}

export default function Contribute() {
  const [tab, setTab] = useState('scan');
  const [done, setDone] = useState(null);
  const [refresh, setRefresh] = useState(0);
  const created = (o) => {
    setDone(o);
    setRefresh((n) => n + 1);
  };

  return (
    <div className="wrap wrap-narrow" style={{ paddingBottom: 72 }}>
      <div className="page-title">
        <h1>Share an opportunity</h1>
        <p>Every submission is checked by a moderator before students see it.</p>
      </div>
      <div style={{ marginTop: 28 }}>
        {done && (
          <Notice kind="ok">
            “{done.title}” was submitted and is waiting for a moderator.{' '}
            <button className="link" onClick={() => setDone(null)}>
              Add another
            </button>
          </Notice>
        )}
        {!done && (
          <>
            <div className="tabs" role="tablist">
              <button className={tab === 'scan' ? 'on' : ''} onClick={() => setTab('scan')}>
                From a scanned notice
              </button>
              <button className={tab === 'manual' ? 'on' : ''} onClick={() => setTab('manual')}>
                Type it in
              </button>
              <button className={tab === 'github' ? 'on' : ''} onClick={() => setTab('github')}>
                From GitHub
              </button>
            </div>
            {tab === 'scan' && <ScanTab onCreated={created} />}
            {tab === 'manual' && <OpportunityForm initial={EMPTY} onDone={created} />}
            {tab === 'github' && <GithubTab onImported={() => setRefresh((n) => n + 1)} />}
          </>
        )}
        <Mine refreshKey={refresh} />
      </div>
    </div>
  );
}
