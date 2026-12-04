import { useState } from 'react';
import { Link } from 'react-router-dom';
import * as api from '../api.js';

export default function Register() {
  const [form, setForm] = useState({ name: '', email: '', password: '' });
  const [error, setError] = useState('');
  const [fields, setFields] = useState({});
  const [done, setDone] = useState(false);
  const [busy, setBusy] = useState(false);

  const update = (key) => (e) => setForm({ ...form, [key]: e.target.value });

  async function onSubmit(e) {
    e.preventDefault();
    setError('');
    setFields({});
    setBusy(true);
    try {
      await api.post('/auth/register', form, { auth: false });
      setDone(true);
    } catch (err) {
      setError(err.message);
      setFields(err.fields || {});
    } finally {
      setBusy(false);
    }
  }

  if (done) {
    return (
      <div className="card narrow">
        <h1>Check your email</h1>
        <p>We sent a verification link to <strong>{form.email}</strong>.</p>
        <p className="muted">Development mode: the link is printed in the Spring Boot terminal, on the line starting with VERIFICATION LINK.</p>
        <Link to="/login">Go to log in</Link>
      </div>
    );
  }

  return (
    <div className="card narrow">
      <h1>Create account</h1>
      <form onSubmit={onSubmit}>
        <label>Name
          <input value={form.name} onChange={update('name')} required />
          {fields.name && <span className="error">{fields.name}</span>}
        </label>
        <label>Email
          <input type="email" value={form.email} onChange={update('email')} required autoComplete="username" />
          {fields.email && <span className="error">{fields.email}</span>}
        </label>
        <label>Password
          <input type="password" value={form.password} onChange={update('password')} required autoComplete="new-password" />
          <span className="hint">8 to 64 characters with a lower case letter, an upper case letter, a digit and a symbol.</span>
          {fields.password && <span className="error">{fields.password}</span>}
        </label>
        {error && !Object.keys(fields).length && <p className="error">{error}</p>}
        <button disabled={busy}>{busy ? 'Creating...' : 'Register'}</button>
      </form>
      <p className="muted">Already registered? <Link to="/login">Log in</Link></p>
    </div>
  );
}
