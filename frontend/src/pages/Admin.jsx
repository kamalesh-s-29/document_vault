import { useCallback, useEffect, useState } from 'react';
import * as api from '../api.js';

const ACTIONS = [
  '', 'REGISTER', 'EMAIL_VERIFIED', 'LOGIN_SUCCESS', 'LOGIN_FAILED', 'LOGIN_LOCKED', 'TOKEN_REUSE_DETECTED',
  'FILE_UPLOAD', 'FILE_DOWNLOAD', 'FILE_DELETE', 'SHARE_CREATE', 'SHARE_REVOKE', 'SHARE_DOWNLOAD',
  'SHARE_DENIED', 'ADMIN_UNLOCK_USER',
];

export default function Admin() {
  const [tab, setTab] = useState('users');
  return (
    <>
      <div className="row tabs">
        <button className={tab === 'users' ? '' : 'secondary'} onClick={() => setTab('users')}>Users</button>
        <button className={tab === 'audit' ? '' : 'secondary'} onClick={() => setTab('audit')}>Audit log</button>
      </div>
      {tab === 'users' ? <Users /> : <AuditLog />}
    </>
  );
}

function Users() {
  const [users, setUsers] = useState([]);
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    try {
      setUsers(await api.get('/admin/users'));
    } catch (err) {
      setError(err.message);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  async function unlock(user) {
    setError('');
    try {
      await api.post(`/admin/users/${user.id}/unlock`);
      await load();
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="card">
      <h2>Users</h2>
      {error && <p className="error">{error}</p>}
      <div className="scroll">
        <table>
          <thead>
            <tr><th>ID</th><th>Name</th><th>Email</th><th>Role</th><th>Verified</th><th>Locked</th><th></th></tr>
          </thead>
          <tbody>
            {users.map((u) => (
              <tr key={u.id}>
                <td>{u.id}</td>
                <td>{u.name}</td>
                <td>{u.email}</td>
                <td>{u.role}</td>
                <td>{u.emailVerified ? 'Yes' : 'No'}</td>
                <td>{u.locked ? 'Yes' : 'No'}</td>
                <td>{u.locked && <button className="secondary" onClick={() => unlock(u)}>Unlock</button>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}

function AuditLog() {
  const [action, setAction] = useState('');
  const [userId, setUserId] = useState('');
  const [page, setPage] = useState(0);
  const [data, setData] = useState({ items: [], total: 0, size: 25 });
  const [error, setError] = useState('');

  const load = useCallback(async () => {
    setError('');
    try {
      const query = new URLSearchParams({ page: String(page), size: '25' });
      if (action) query.set('action', action);
      if (userId.trim()) query.set('userId', userId.trim());
      setData(await api.get(`/admin/audit-logs?${query.toString()}`));
    } catch (err) {
      setError(err.message);
    }
  }, [action, userId, page]);

  useEffect(() => {
    load();
  }, [load]);

  const lastPage = Math.max(0, Math.ceil(data.total / data.size) - 1);

  return (
    <div className="card">
      <h2>Audit log</h2>
      <div className="grid">
        <label>Action
          <select value={action} onChange={(e) => { setAction(e.target.value); setPage(0); }}>
            {ACTIONS.map((a) => <option key={a} value={a}>{a || 'All actions'}</option>)}
          </select>
        </label>
        <label>User ID
          <input value={userId} onChange={(e) => { setUserId(e.target.value.replace(/\D/g, '')); setPage(0); }} placeholder="All users" />
        </label>
      </div>
      {error && <p className="error">{error}</p>}
      <div className="scroll">
        <table>
          <thead>
            <tr><th>Time</th><th>User</th><th>Action</th><th>Target</th><th>IP</th></tr>
          </thead>
          <tbody>
            {data.items.map((e) => (
              <tr key={e.id}>
                <td>{api.formatDate(e.createdAt)}</td>
                <td>{e.userId ?? 'anonymous'}</td>
                <td>{e.action}</td>
                <td>{e.targetType ? `${e.targetType} ${e.targetId ?? ''}` : ''}</td>
                <td>{e.ipAddress}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <div className="row between">
        <span className="muted">{data.total} entries. Page {page + 1} of {lastPage + 1}</span>
        <div className="row">
          <button className="secondary" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
          <button className="secondary" disabled={page >= lastPage} onClick={() => setPage(page + 1)}>Next</button>
        </div>
      </div>
    </div>
  );
}
