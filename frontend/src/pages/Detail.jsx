import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api } from '../api.js';
import { useAuth } from '../auth.jsx';
import { Checklist, LevelText, Loading, MatchRing, Notice, TypeTag, When, useToast } from '../components.jsx';
import { MODERATION_LABEL, STATUS_LABEL, formatDate } from '../format.js';

const STATUSES = Object.keys(STATUS_LABEL);

export default function Detail() {
  const { id } = useParams();
  const { user } = useAuth();
  const navigate = useNavigate();
  const [o, setO] = useState(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [toast, toastNode] = useToast();

  useEffect(() => {
    let live = true;
    setO(null);
    setError('');
    api
      .get(`/opportunities/${id}`)
      .then((r) => live && setO(r))
      .catch((e) => live && setError(e.status === 404 ? 'This opportunity is not available.' : e.message));
    return () => {
      live = false;
    };
  }, [id, user?.id]);

  if (error)
    return (
      <div className="wrap section">
        <Notice>{error}</Notice>
        <Link to="/" className="btn ghost">
          Back to discover
        </Link>
      </div>
    );
  if (!o) return <Loading />;

  const published = o.status === 'PUBLISHED';
  const closed = o.daysLeft !== null && o.daysLeft < 0;

  const requireSignIn = () => navigate('/login', { state: { from: `/opportunities/${o.id}` } });

  const save = async () => {
    if (!user) return requireSignIn();
    setBusy(true);
    try {
      await api.put(`/saved/${o.id}`);
      setO({ ...o, savedStatus: 'SAVED' });
      toast('Saved to your list');
    } catch (e) {
      toast(e.message);
    } finally {
      setBusy(false);
    }
  };

  const unsave = async () => {
    setBusy(true);
    try {
      await api.del(`/saved/${o.id}`);
      setO({ ...o, savedStatus: null });
      toast('Removed from your list');
    } catch (e) {
      toast(e.message);
    } finally {
      setBusy(false);
    }
  };

  const setStatus = async (status) => {
    try {
      await api.patch(`/saved/${o.id}`, { status });
      setO({ ...o, savedStatus: status });
      toast(`Marked as ${STATUS_LABEL[status].toLowerCase()}`);
    } catch (e) {
      toast(e.message);
    }
  };

  const m = o.match;
  const haveSkills = new Set((m?.checklist || []).filter((c) => c.status === 'MET').map((c) => c.label.toLowerCase()));

  return (
    <>
      <div className="page-head">
        <div className="wrap">
          <Link to="/" className="crumb">
            ← All opportunities
          </Link>
          <h1>{o.title}</h1>
          <p className="org">{o.organization}</p>
        </div>
      </div>

      <div className="wrap detail">
        <article>
          {!published && (
            <Notice kind="warn">
              This listing is {MODERATION_LABEL[o.status].toLowerCase()} and not visible to students yet.
            </Notice>
          )}

          <dl className="facts">
            <div>
              <dt>Type</dt>
              <dd>
                <TypeTag type={o.type} />
              </dd>
            </div>
            <div>
              <dt>Closes</dt>
              <dd>
                {o.deadline ? formatDate(o.deadline) : 'No fixed date'}
                <br />
                <When daysLeft={o.daysLeft} deadline={o.deadline} />
              </dd>
            </div>
            <div>
              <dt>Level</dt>
              <dd>
                <LevelText levels={[...o.levels]} />
              </dd>
            </div>
            <div>
              <dt>Where</dt>
              <dd>{o.location || 'Not specified'}</dd>
            </div>
          </dl>

          <section className="block">
            <h2>About this opportunity</h2>
            <p className="prose">{o.description || 'No description was provided.'}</p>
          </section>

          {o.eligibilityNotes && (
            <section className="block">
              <h2>Who can apply</h2>
              <p className="prose">{o.eligibilityNotes}</p>
            </section>
          )}

          {o.requiredSkills.length > 0 && (
            <section className="block">
              <h2>Skills asked for</h2>
              <div className="pills">
                {o.requiredSkills.map((s) => (
                  <span key={s} className={`pill${haveSkills.has(s.toLowerCase()) ? ' have' : ''}`}>
                    {s}
                  </span>
                ))}
              </div>
            </section>
          )}

          {o.departments.length > 0 && (
            <section className="block">
              <h2>Departments</h2>
              <div className="pills">
                {o.departments.map((d) => (
                  <span key={d} className="pill">
                    {d}
                  </span>
                ))}
              </div>
            </section>
          )}
        </article>

        <aside className="aside">
          <div className="panel">
            {published && !closed && o.applyUrl && (
              <a className="btn brass block" href={o.applyUrl} target="_blank" rel="noopener noreferrer">
                Apply on the official page
              </a>
            )}
            {closed && <Notice kind="warn">Applications have closed.</Notice>}
            {published && (
              <div className="stack" style={{ marginTop: o.applyUrl && !closed ? 12 : 0 }}>
                {o.savedStatus ? (
                  <>
                    <label className="field" style={{ marginBottom: 0 }}>
                      <span className="label">Your progress</span>
                      <select className="select" value={o.savedStatus} onChange={(e) => setStatus(e.target.value)}>
                        {STATUSES.map((s) => (
                          <option key={s} value={s}>
                            {STATUS_LABEL[s]}
                          </option>
                        ))}
                      </select>
                    </label>
                    <button className="btn ghost small" disabled={busy} onClick={unsave}>
                      Remove from saved
                    </button>
                  </>
                ) : (
                  <button className="btn ghost block" disabled={busy} onClick={save}>
                    Save for later
                  </button>
                )}
              </div>
            )}
          </div>

          {m && (
            <div className="panel">
              <h3>Your fit</h3>
              <div className="fitbox">
                <MatchRing match={m} large />
                <p>
                  <b>{m.eligible ? { STRONG: 'Strong match', GOOD: 'Good match', PARTIAL: 'Partial match', LOW: 'Low match' }[m.band] : 'Not eligible yet'}</b>
                  {m.eligible ? 'Based on your skills, level, department and interests.' : 'At least one requirement is not met.'}
                </p>
              </div>
              <Checklist items={m.checklist} />
            </div>
          )}

          {!user && (
            <div className="panel">
              <h3>See how well you fit</h3>
              <p style={{ color: 'var(--ink-soft)', marginBottom: 14, fontSize: 15 }}>
                Add your skills and department to your profile and Sujog will check every requirement for you.
              </p>
              <Link to="/register" className="btn block">
                Create a free account
              </Link>
            </div>
          )}
          {user && !m && published && (
            <div className="panel">
              <h3>Complete your profile</h3>
              <p style={{ color: 'var(--ink-soft)', marginBottom: 14, fontSize: 15 }}>Your fit appears once your profile has a few details.</p>
              <Link to="/profile" className="btn ghost block">
                Open profile
              </Link>
            </div>
          )}
        </aside>
      </div>
      {toastNode}
    </>
  );
}
