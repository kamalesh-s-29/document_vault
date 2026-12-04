import { useState } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth.jsx';
import * as api from '../api.js';

export default function Login() {
  const { user, login } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [info, setInfo] = useState('');
  const [needsVerify, setNeedsVerify] = useState(false);
  const [busy, setBusy] = useState(false);

  if (user) return <Navigate to="/" replace />;

  async function onSubmit(e) {
    e.preventDefault();
    setError('');
    setInfo('');
    setNeedsVerify(false);
    setBusy(true);
    try {
      await login(email, password);
      navigate('/');
    } catch (err) {
      setError(err.message);
      setNeedsVerify(err.status === 403);
    } finally {
      setBusy(false);
    }
  }

  async function onResend() {
    setError('');
    try {
      const data = await api.post('/auth/resend-verification', { email }, { auth: false });
      setInfo(data.message);
      setNeedsVerify(false);
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <div className="card narrow">
      <h1>Log in</h1>
      <form onSubmit={onSubmit}>
        <label>Email
          <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} required autoComplete="username" />
        </label>
        <label>Password
          <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required autoComplete="current-password" />
        </label>
        {error && <p className="error">{error}</p>}
        {info && <p className="success">{info}</p>}
        <button disabled={busy}>{busy ? 'Logging in...' : 'Log in'}</button>
      </form>
      {needsVerify && (
        <p><button type="button" className="secondary" onClick={onResend}>Resend verification email</button></p>
      )}
      <p className="muted">No account? <Link to="/register">Register</Link></p>
    </div>
  );
}
