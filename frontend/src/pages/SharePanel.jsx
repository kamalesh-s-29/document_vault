import { useCallback, useEffect, useState } from 'react';
import * as api from '../api.js';

const EXPIRY_OPTIONS = [
  { label: '15 minutes', value: 15 },
  { label: '1 hour', value: 60 },
  { label: '1 day', value: 1440 },
  { label: '7 days', value: 10080 },
];

export default function SharePanel({ file, onClose }) {
  const [minutes, setMinutes] = useState(60);
  const [maxDownloads, setMaxDownloads] = useState(1);
  const [password, setPassword] = useState('');
  const [created, setCreated] = useState(null);
  const [links, setLinks] = useState([]);
  const [error, setError] = useState('');
  const [copied, setCopied] = useState(false);

  const loadLinks = useCallback(async () => {
    try {
      setLinks(await api.get(`/files/${file.id}/shares`));
    } catch (err) {
      setError(err.message);
    }
  }, [file.id]);

  useEffect(() => {
    loadLinks();
  }, [loadLinks]);

  async function onCreate(e) {
    e.preventDefault();
    setError('');
    setCopied(false);
    try {
      const result = await api.post(`/files/${file.id}/shares`, {
        expiresInMinutes: Number(minutes),
        maxDownloads: Number(maxDownloads),
        password: password || null,
      });
      setCreated({ ...result, url: `${window.location.origin}/s/${result.token}` });
      setPassword('');
      await loadLinks();
    } catch (err) {
      const detail = err.fields ? Object.values(err.fields).join(' ') : '';
      setError(detail || err.message);
    }
  }

  async function onRevoke(link) {
    setError('');
    try {
      await api.del(`/shares/${link.id}`);
      await loadLinks();
    } catch (err) {
      setError(err.message);
    }
  }

  async function onCopy() {
    try {
      await navigator.clipboard.writeText(created.url);
      setCopied(true);
    } catch {
      setError('Could not copy. Select the link and copy it by hand.');
    }
  }

  function status(link) {
    if (link.revoked) return 'Revoked';
    if (new Date(link.expiresAt) < new Date()) return 'Expired';
    if (link.downloadCount >= link.maxDownloads) return 'Used up';
    return 'Active';
  }

  return (
    <div className="card">
      <div className="row between">
        <h2>Share "{file.name}"</h2>
        <button className="secondary" onClick={onClose}>Close</button>
      </div>

      <form onSubmit={onCreate} className="grid">
        <label>Expires after
          <select value={minutes} onChange={(e) => setMinutes(e.target.value)}>
            {EXPIRY_OPTIONS.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
          </select>
        </label>
        <label>Maximum downloads
          <input type="number" min="1" max="100" value={maxDownloads} onChange={(e) => setMaxDownloads(e.target.value)} />
        </label>
        <label>Password (optional)
          <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="new-password" />
        </label>
        <button>Create link</button>
      </form>

      {error && <p className="error">{error}</p>}

      {created && (
        <div className="notice">
          <p><strong>Copy this link now.</strong> For security it is shown only once.</p>
          <input readOnly value={created.url} onFocus={(e) => e.target.select()} />
          <button className="secondary" onClick={onCopy}>{copied ? 'Copied' : 'Copy link'}</button>
        </div>
      )}

      <h3>Links for this file</h3>
      {links.length === 0 ? (
        <p className="muted">No links yet.</p>
      ) : (
        <div className="scroll">
          <table>
            <thead>
              <tr><th>Created</th><th>Expires</th><th>Downloads</th><th>Password</th><th>Status</th><th></th></tr>
            </thead>
            <tbody>
              {links.map((l) => (
                <tr key={l.id}>
                  <td>{api.formatDate(l.createdAt)}</td>
                  <td>{api.formatDate(l.expiresAt)}</td>
                  <td>{l.downloadCount} / {l.maxDownloads}</td>
                  <td>{l.passwordProtected ? 'Yes' : 'No'}</td>
                  <td>{status(l)}</td>
                  <td>{status(l) === 'Active' && <button className="danger" onClick={() => onRevoke(l)}>Revoke</button>}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
