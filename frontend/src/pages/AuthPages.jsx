import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth.jsx';
import { Field, Notice } from '../components.jsx';

function Art({ title, text }) {
  return (
    <div className="auth-art">
      <h2>{title}</h2>
      <p>{text}</p>
    </div>
  );
}

export function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    try {
      await login(email, password);
      navigate(location.state?.from || '/', { replace: true });
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  };

  const demo = (address) => {
    setEmail(address);
    setPassword('Sujog@2026');
  };

  return (
    <div className="auth">
      <Art title="Welcome back." text="Your saved list, applications and match alerts are right where you left them." />
      <div className="auth-form">
        <form onSubmit={submit}>
          <h1>Sign in</h1>
          <p className="sub">
            New here? <Link to="/register" className="link">Create an account</Link>
          </p>
          <Notice>{error}</Notice>
          <Field label="Email" htmlFor="email">
            <input id="email" className="input" type="email" autoComplete="email" required value={email} onChange={(e) => setEmail(e.target.value)} />
          </Field>
          <Field label="Password" htmlFor="password">
            <input id="password" className="input" type="password" autoComplete="current-password" required value={password} onChange={(e) => setPassword(e.target.value)} />
          </Field>
          <button className="btn block" disabled={busy}>
            {busy ? 'Signing in…' : 'Sign in'}
          </button>
          <div className="demo">
            Demo accounts (password <b>Sujog@2026</b>):{' '}
            {['student', 'contributor', 'moderator', 'admin'].map((r, i) => (
              <span key={r}>
                {i > 0 && ', '}
                <button type="button" onClick={() => demo(`${r}@sujog.dev`)}>
                  {r}
                </button>
              </span>
            ))}
          </div>
        </form>
      </div>
    </div>
  );
}

export function Register() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ fullName: '', email: '', password: '', role: 'STUDENT' });
  const [error, setError] = useState('');
  const [fields, setFields] = useState({});
  const [busy, setBusy] = useState(false);
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError('');
    setFields({});
    try {
      await register(form);
      navigate(form.role === 'STUDENT' ? '/profile' : '/contribute', { replace: true });
    } catch (err) {
      setError(err.message);
      setFields(err.fields);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth">
      <Art title="Stop searching in ten tabs." text="One profile, every opportunity, and a clear answer to whether you are eligible." />
      <div className="auth-form">
        <form onSubmit={submit}>
          <h1>Create your account</h1>
          <p className="sub">
            Already registered? <Link to="/login" className="link">Sign in</Link>
          </p>
          <Notice>{error}</Notice>
          <Field label="Full name" htmlFor="fullName" error={fields.fullName}>
            <input id="fullName" className="input" required autoComplete="name" value={form.fullName} onChange={set('fullName')} />
          </Field>
          <Field label="Email" htmlFor="email" error={fields.email}>
            <input id="email" className="input" type="email" required autoComplete="email" value={form.email} onChange={set('email')} />
          </Field>
          <Field label="Password" htmlFor="password" hint="At least 8 characters." error={fields.password}>
            <input id="password" className="input" type="password" required minLength={8} autoComplete="new-password" value={form.password} onChange={set('password')} />
          </Field>
          <Field label="I want to" htmlFor="role">
            <select id="role" className="select" value={form.role} onChange={set('role')}>
              <option value="STUDENT">Find opportunities</option>
              <option value="CONTRIBUTOR">Find and share opportunities</option>
            </select>
          </Field>
          <button className="btn block" disabled={busy}>
            {busy ? 'Creating…' : 'Create account'}
          </button>
        </form>
      </div>
    </div>
  );
}
