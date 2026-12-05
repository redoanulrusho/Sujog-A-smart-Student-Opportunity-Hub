import { useEffect, useState } from 'react';
import { api } from '../api.js';
import { Field, Loading, Notice } from '../components.jsx';
import { LEVEL_LABEL, splitList } from '../format.js';

export default function Profile() {
  const [form, setForm] = useState(null);
  const [error, setError] = useState('');
  const [fields, setFields] = useState({});
  const [saved, setSaved] = useState(false);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    api
      .get('/profile')
      .then((p) =>
        setForm({
          university: p.university || '',
          department: p.department || '',
          level: p.level || '',
          cgpa: p.cgpa ?? '',
          skills: (p.skills || []).join(', '),
          interests: (p.interests || []).join(', '),
          bio: p.bio || '',
        }),
      )
      .catch((e) => setError(e.message));
  }, []);

  if (!form) return error ? <div className="wrap section"><Notice>{error}</Notice></div> : <Loading />;

  const set = (k) => (e) => {
    setSaved(false);
    setForm({ ...form, [k]: e.target.value });
  };

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    setFields({});
    try {
      await api.put('/profile', {
        university: form.university,
        department: form.department,
        level: form.level || null,
        cgpa: form.cgpa === '' ? null : Number(form.cgpa),
        skills: splitList(form.skills),
        interests: splitList(form.interests),
        bio: form.bio,
      });
      setSaved(true);
    } catch (err) {
      setError(err.message);
      setFields(err.fields);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="wrap wrap-narrow">
      <div className="page-title">
        <h1>Your profile</h1>
        <p>This is what every match score and eligibility checklist is built from. Keep it honest and current.</p>
      </div>
      <form className="card" style={{ marginTop: 28, marginBottom: 72 }} onSubmit={submit}>
        <Notice>{error}</Notice>
        {saved && <Notice kind="ok">Profile saved. Your match scores are updated.</Notice>}
        <Field label="University" htmlFor="university">
          <input id="university" className="input" value={form.university} onChange={set('university')} />
        </Field>
        <div className="grid-2">
          <Field label="Department" htmlFor="department" hint="For example CSE, EEE, Economics">
            <input id="department" className="input" value={form.department} onChange={set('department')} />
          </Field>
          <Field label="Level of study" htmlFor="level">
            <select id="level" className="select" value={form.level} onChange={set('level')}>
              <option value="">Select</option>
              {Object.entries(LEVEL_LABEL).map(([k, v]) => (
                <option key={k} value={k}>
                  {v}
                </option>
              ))}
            </select>
          </Field>
        </div>
        <Field label="CGPA" htmlFor="cgpa" hint="On a 4.00 or 5.00 scale, as printed on your transcript" error={fields.cgpa}>
          <input id="cgpa" className="input" type="number" step="0.01" min="0" max="5" value={form.cgpa} onChange={set('cgpa')} style={{ maxWidth: 160 }} />
        </Field>
        <Field label="Skills" htmlFor="skills" hint="Separate with commas: Java, Python, SQL, Figma">
          <textarea id="skills" className="textarea" style={{ minHeight: 80 }} value={form.skills} onChange={set('skills')} />
        </Field>
        <Field label="Interests" htmlFor="interests" hint="Topics you care about: open source, research, policy">
          <textarea id="interests" className="textarea" style={{ minHeight: 80 }} value={form.interests} onChange={set('interests')} />
        </Field>
        <Field label="About you" htmlFor="bio" error={fields.bio}>
          <textarea id="bio" className="textarea" value={form.bio} onChange={set('bio')} />
        </Field>
        <button className="btn" disabled={busy}>
          {busy ? 'Saving…' : 'Save profile'}
        </button>
      </form>
    </div>
  );
}
