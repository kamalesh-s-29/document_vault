import { useCallback, useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import * as api from '../api.js';

// Public page: anyone with the link can open it. No login.
export default function SharePage() {
  const { token } = useParams();
  const [info, setInfo] = useState(null);
  const [invalid, setInvalid] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [finished, setFinished] = useState(false);

  const load = useCallback(async () => {
    try {
      setInfo(await api.get(`/public/shares/${encodeURIComponent(token)}`, { auth: false }));
      setInvalid('');
    } catch (err) {
      setInvalid(err.status === 429 ? err.message : 'This link is invalid or has expired.');
    }
  }, [token]);

  useEffect(() => {
    load();
  }, [load]);

  async function onDownload(e) {
    e.preventDefault();
    setError('');
    setBusy(true);
    try {
      const blob = await api.download(`/public/shares/${encodeURIComponent(token)}/download`, {
        method: 'POST',
        json: { password: password || null },
        auth: false,
      });
      api.saveBlob(blob, info.fileName);
      setFinished(true);
    } catch (err) {
      setError(err.status === 403 ? 'Incorrect password.' : err.message);
    } finally {
      setBusy(false);
    }
  }

  if (invalid) {
    return <div className="card narrow"><h1>Document Vault</h1><p className="error">{invalid}</p></div>;
  }
  if (!info) {
    return <p className="center">Loading...</p>;
  }

  return (
    <div className="card narrow">
      <h1>Document Vault</h1>
      <p>Someone shared a file with you.</p>
      <p><strong>{info.fileName}</strong> <span className="muted">({api.formatSize(info.sizeBytes)})</span></p>
      <p className="muted">This link expires {api.formatDate(info.expiresAt)}.</p>
      <form onSubmit={onDownload}>
        {info.requiresPassword && (
          <label>Password
            <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required />
          </label>
        )}
        {error && <p className="error">{error}</p>}
        <button disabled={busy}>{busy ? 'Preparing...' : 'Download'}</button>
      </form>
      {finished && <p className="success">Download started. The link may now be used up.</p>}
    </div>
  );
}
