import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, NavLink, Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import { api } from './api.js';
import { useAuth } from './auth.jsx';
import { Loading } from './components.jsx';
import { timeAgo } from './format.js';
import Home from './pages/Home.jsx';
import Detail from './pages/Detail.jsx';
import { Login, Register } from './pages/AuthPages.jsx';
import Profile from './pages/Profile.jsx';
import Saved from './pages/Saved.jsx';
import Contribute from './pages/Contribute.jsx';
import Moderation from './pages/Moderation.jsx';
import Admin from './pages/Admin.jsx';

function useClickAway(ref, onAway) {
  useEffect(() => {
    const handler = (e) => ref.current && !ref.current.contains(e.target) && onAway();
    document.addEventListener('mousedown', handler);
    return () => document.removeEventListener('mousedown', handler);
  }, [ref, onAway]);
}

function Bell() {
  const [open, setOpen] = useState(false);
  const [data, setData] = useState({ items: [], unread: 0 });
  const ref = useRef(null);
  const navigate = useNavigate();
  const close = useCallback(() => setOpen(false), []);
  useClickAway(ref, close);

  const load = useCallback(() => api.get('/notifications').then(setData).catch(() => {}), []);
  useEffect(() => {
    load();
    const id = setInterval(load, 60000);
    return () => clearInterval(id);
  }, [load]);

  const openItem = async (n) => {
    if (!n.read) await api.post(`/notifications/${n.id}/read`).catch(() => {});
    setOpen(false);
    load();
    if (n.link) navigate(n.link);
  };
  const readAll = async () => {
    await api.post('/notifications/read-all').catch(() => {});
    load();
  };

  return (
    <div className="menu-wrap" ref={ref}>
      <button
        className="icon-btn"
        aria-label={`Notifications${data.unread ? `, ${data.unread} unread` : ''}`}
        aria-expanded={open}
        onClick={() => setOpen((v) => !v)}
      >
        <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.7" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M6 9a6 6 0 1 1 12 0c0 6 2.5 7.5 2.5 7.5h-17S6 15 6 9Z" />
          <path d="M10 20a2 2 0 0 0 4 0" />
        </svg>
        {data.unread > 0 && <span className="dot">{data.unread > 9 ? '9+' : data.unread}</span>}
      </button>
      {open && (
        <div className="pop">
          <div className="pop-head">
            <h3>Notifications</h3>
            {data.unread > 0 && (
              <button className="link" onClick={readAll}>
                Mark all read
              </button>
            )}
          </div>
          <div className="pop-list">
            {data.items.length === 0 && <p className="pop-item"><span>Nothing yet. Matches and deadline reminders will appear here.</span></p>}
            {data.items.map((n) => (
              <button key={n.id} className={`pop-item${n.read ? '' : ' unread'}`} onClick={() => openItem(n)}>
                <b>{n.title}</b>
                <span>
                  {n.body ? `${n.body} · ` : ''}
                  {timeAgo(n.createdAt)}
                </span>
              </button>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}

function AccountMenu() {
  const { user, logout } = useAuth();
  const [open, setOpen] = useState(false);
  const ref = useRef(null);
  const navigate = useNavigate();
  const close = useCallback(() => setOpen(false), []);
  useClickAway(ref, close);
  const initial = (user.fullName || user.email).trim().charAt(0).toUpperCase();
  return (
    <div className="menu-wrap" ref={ref}>
      <button className="avatar" aria-label="Account menu" aria-expanded={open} onClick={() => setOpen((v) => !v)}>
        {initial}
      </button>
      {open && (
        <div className="pop">
          <div className="pop-who">
            <b>{user.fullName}</b>
            <span>
              {user.email} · {user.role.toLowerCase()}
            </span>
          </div>
          <div className="pop-menu" onClick={() => setOpen(false)}>
            <Link to="/profile">Your profile</Link>
            <Link to="/saved">Saved and applications</Link>
            <button
              onClick={() => {
                logout();
                navigate('/');
              }}
            >
              Sign out
            </button>
          </div>
        </div>
      )}
    </div>
  );
}

function links(can) {
  const items = [
    { to: '/', label: 'Discover', end: true },
    { to: '/saved', label: 'Saved' },
  ];
  if (can.contribute) items.push({ to: '/contribute', label: 'Contribute' });
  if (can.moderate) items.push({ to: '/moderation', label: 'Moderation' });
  if (can.admin) items.push({ to: '/admin', label: 'Admin' });
  return items;
}

function Header() {
  const { user, can } = useAuth();
  const items = links(can);
  return (
    <>
      <header className="topbar">
        <div className="wrap">
          <Link to="/" className="wordmark" aria-label="Sujog home">
            Sujog <small>সুযোগ</small>
          </Link>
          <nav className="nav" aria-label="Main">
            {items.map((i) => (
              <NavLink key={i.to} to={i.to} end={i.end} className={({ isActive }) => (isActive ? 'active' : '')}>
                {i.label}
              </NavLink>
            ))}
          </nav>
          <div className="top-actions">
            {user ? (
              <>
                <Bell />
                <AccountMenu />
              </>
            ) : (
              <>
                <Link to="/login" className="btn ghost small" style={{ color: '#f1f2ee', borderColor: 'rgba(255,255,255,.25)' }}>
                  Sign in
                </Link>
                <Link to="/register" className="btn brass small">
                  Create account
                </Link>
              </>
            )}
          </div>
        </div>
      </header>
      {user && (
        <nav className="mobile-nav" aria-label="Main (mobile)">
          {items.map((i) => (
            <NavLink key={i.to} to={i.to} end={i.end} className={({ isActive }) => (isActive ? 'active' : '')}>
              {i.label}
            </NavLink>
          ))}
        </nav>
      )}
    </>
  );
}

function Footer() {
  return (
    <footer className="footer">
      <div className="wrap">
        <div>
          <b>Sujog</b>
          <p>Scholarships, internships, fellowships and open-source work, in one place.</p>
        </div>
        <p>Always confirm details with the organisation before you apply.</p>
      </div>
    </footer>
  );
}

function Guard({ allow, children }) {
  const { user, ready, can } = useAuth();
  const location = useLocation();
  if (!ready) return <Loading />;
  if (!user) return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  if (allow && !can[allow]) return <Navigate to="/" replace />;
  return children;
}

export default function App() {
  const { pathname } = useLocation();
  useEffect(() => {
    window.scrollTo(0, 0);
  }, [pathname]);
  const bare = pathname === '/login' || pathname === '/register';
  return (
    <>
      <Header />
      <main>
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="/opportunities/:id" element={<Detail />} />
          <Route path="/login" element={<Login />} />
          <Route path="/register" element={<Register />} />
          <Route path="/profile" element={<Guard><Profile /></Guard>} />
          <Route path="/saved" element={<Guard><Saved /></Guard>} />
          <Route path="/contribute" element={<Guard allow="contribute"><Contribute /></Guard>} />
          <Route path="/moderation" element={<Guard allow="moderate"><Moderation /></Guard>} />
          <Route path="/admin" element={<Guard allow="admin"><Admin /></Guard>} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
      {!bare && <Footer />}
    </>
  );
}
