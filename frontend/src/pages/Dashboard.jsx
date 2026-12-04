import { useCallback, useEffect, useRef, useState } from 'react';
import * as api from '../api.js';
import SharePanel from './SharePanel.jsx';

export default function Dashboard() {
  const [files, setFiles] = useState([]);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [shareFor, setShareFor] = useState(null);
  const inputRef = useRef(null);

  const load = useCallback(async () => {
    try {
      setFiles(await api.get('/files'));
    } catch (err) {
      setError(err.message);
    }
  }, []);

  useEffect(() => {
    load();
  }, [load]);

  async function onUpload(e) {
    e.preventDefault();
    const file = inputRef.current.files[0];
    if (!file) {
      setError('Choose a file first.');
      return;
    }
    setBusy(true);
    setError('');
    try {
      const form = new FormData();
      form.append('file', file);
      await api.upload('/files', form);
      inputRef.current.value = '';
      await load();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }

  async function onDownload(file) {
    setError('');
    try {
      const blob = await api.download(`/files/${file.id}/download`);
      api.saveBlob(blob, file.name);
    } catch (err) {
      setError(err.message);
    }
  }

  async function onDelete(file) {
    if (!window.confirm(`Delete "${file.name}"? Its share links stop working too.`)) return;
    setError('');
    try {
      await api.del(`/files/${file.id}`);
      if (shareFor && shareFor.id === file.id) setShareFor(null);
      await load();
    } catch (err) {
      setError(err.message);
    }
  }

  return (
    <>
      <div className="card">
        <h2>Upload a file</h2>
        <p className="muted">Files are encrypted on the server before they are stored. Maximum size 10 MB.</p>
        <form onSubmit={onUpload} className="row">
          <input type="file" ref={inputRef} />
          <button disabled={busy}>{busy ? 'Encrypting and uploading...' : 'Upload'}</button>
        </form>
      </div>

      {error && <p className="error">{error}</p>}

      <div className="card">
        <h2>My files</h2>
        {files.length === 0 ? (
          <p className="muted">No files yet.</p>
        ) : (
          <div className="scroll">
            <table>
              <thead>
                <tr><th>Name</th><th>Size</th><th>Uploaded</th><th></th></tr>
              </thead>
              <tbody>
                {files.map((f) => (
                  <tr key={f.id}>
                    <td>{f.name}</td>
                    <td>{api.formatSize(f.sizeBytes)}</td>
                    <td>{api.formatDate(f.createdAt)}</td>
                    <td className="actions">
                      <button className="secondary" onClick={() => onDownload(f)}>Download</button>
                      <button className="secondary" onClick={() => setShareFor(f)}>Share</button>
                      <button className="danger" onClick={() => onDelete(f)}>Delete</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {shareFor && <SharePanel key={shareFor.id} file={shareFor} onClose={() => setShareFor(null)} />}
    </>
  );
}
