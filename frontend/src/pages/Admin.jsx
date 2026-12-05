import { useCallback, useEffect, useState } from 'react';
import { api } from '../api.js';
import { useAuth } from '../auth.jsx';
import { Loading, Notice, useToast } from '../components.jsx';

const ROLES = ['STUDENT', 'CONTRIBUTOR', 'MODERATOR', 'ADMIN'];

export default function Admin() {
  const { user: me } = useAuth();
  const [stats, setStats] = useState(null);
  const [users, setUsers] = useState(null);
  const [error, setError] = useState('');
  const [toast, toastNode] = useToast();

  const load = useCallback(() => {
    api.get('/admin/stats').then(setStats).catch((e) => setError(e.message));
    api.get('/admin/users', { size: 100 }).then(setUsers).catch((e) => setError(e.message));
  }, []);
  useEffect(load, [load]);

  const changeRole = async (u, role) => {
    try {
      await api.patch(`/admin/users/${u.id}/role`, { role });
      toast(`${u.fullName} is now ${role.toLowerCase()}`);
      load();
    } catch (e) {
      toast(e.message);
    }
  };
  const toggle = async (u) => {
    try {
      await api.patch(`/admin/users/${u.id}/enabled`, { enabled: !u.enabled });
      toast(u.enabled ? `${u.fullName} was suspended` : `${u.fullName} was restored`);
      load();
    } catch (e) {
      toast(e.message);
    }
  };
  const runMaintenance = async () => {
    try {
      const r = await api.post('/admin/maintenance/run');
      toast(`${r.expired} closed, ${r.reminders} reminders sent`);
      load();
    } catch (e) {
      toast(e.message);
    }
  };

  return (
    <div className="wrap" style={{ paddingBottom: 72 }}>
      <div className="page-title">
        <h1>Administration</h1>
        <p>People, roles and the health of the catalogue.</p>
      </div>
      <Notice>{error}</Notice>
      {!stats || !users ? (
        !error && <Loading />
      ) : (
        <>
          <div className="stat-row">
            <div className="stat"><b>{stats.users}</b><span>Accounts</span></div>
            <div className="stat"><b>{stats.awaitingReview}</b><span>Awaiting review</span></div>
            <div className="stat"><b>{stats.verified}</b><span>Verified</span></div>
            <div className="stat"><b>{stats.published}</b><span>Published</span></div>
            <div className="stat"><b>{stats.expired}</b><span>Expired</span></div>
          </div>
          <div style={{ marginBottom: 32 }}>
            <button className="btn ghost small" onClick={runMaintenance}>
              Run expiry and reminders now
            </button>
          </div>
          <div className="scroll-x">
            <table className="table">
              <thead>
                <tr>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Role</th>
                  <th>Account</th>
                </tr>
              </thead>
              <tbody>
                {users.content.map((u) => (
                  <tr key={u.id}>
                    <td>{u.fullName}</td>
                    <td>{u.email}</td>
                    <td>
                      <select
                        className="select"
                        aria-label={`Role for ${u.fullName}`}
                        value={u.role}
                        disabled={u.id === me.id}
                        onChange={(e) => changeRole(u, e.target.value)}
                      >
                        {ROLES.map((r) => (
                          <option key={r} value={r}>
                            {r.charAt(0) + r.slice(1).toLowerCase()}
                          </option>
                        ))}
                      </select>
                    </td>
                    <td>
                      <button className={`btn small ${u.enabled ? 'danger' : 'ghost'}`} disabled={u.id === me.id} onClick={() => toggle(u)}>
                        {u.enabled ? 'Suspend' : 'Restore'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}
      {toastNode}
    </div>
  );
}
