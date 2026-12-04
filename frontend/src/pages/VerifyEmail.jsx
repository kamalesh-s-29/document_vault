import { useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import * as api from '../api.js';

export default function VerifyEmail() {
  const [params] = useSearchParams();
  const [state, setState] = useState({ status: 'working', message: '' });
  const started = useRef(false);

  useEffect(() => {
    // A verification link works only once. StrictMode runs effects twice in development,
    // so this guard stops the second call from reporting "already used".
    if (started.current) return;
    started.current = true;

    const token = params.get('token');
    if (!token) {
      setState({ status: 'error', message: 'This link has no token.' });
      return;
    }
    api.get(`/auth/verify-email?token=${encodeURIComponent(token)}`, { auth: false })
      .then((data) => setState({ status: 'ok', message: data.message }))
      .catch((err) => setState({ status: 'error', message: err.message }));
  }, [params]);

  return (
    <div className="card narrow">
      <h1>Email verification</h1>
      {state.status === 'working' && <p>Verifying...</p>}
      {state.status === 'ok' && <p className="success">{state.message}</p>}
      {state.status === 'error' && <p className="error">{state.message}</p>}
      <Link to="/login">Go to log in</Link>
    </div>
  );
}
