// All calls to the backend go through here.
// The access token lives only in memory. The refresh token lives in sessionStorage, so it is
// cleared when the tab closes. (Production apps usually use httpOnly cookies instead.)

let accessToken = null;
let refreshPromise = null;

export class ApiError extends Error {
  constructor(status, message, fields) {
    super(message);
    this.status = status;
    this.fields = fields || null;
  }
}

export function hasSession() {
  return Boolean(sessionStorage.getItem('rt'));
}

export function getRefreshToken() {
  return sessionStorage.getItem('rt');
}

export function saveTokens(data) {
  accessToken = data.accessToken;
  sessionStorage.setItem('rt', data.refreshToken);
}

export function clearTokens() {
  accessToken = null;
  sessionStorage.removeItem('rt');
}

// Refresh tokens work only once. If two refreshes ran at the same time (React StrictMode does
// this in development), the second would look like token theft and end the session. Sharing one
// promise makes sure only a single refresh request is ever in flight.
export function refreshSession() {
  if (refreshPromise) return refreshPromise;
  const token = getRefreshToken();
  if (!token) return Promise.resolve(false);

  refreshPromise = fetch('/api/auth/refresh', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ refreshToken: token }),
  })
    .then(async (res) => {
      if (!res.ok) {
        clearTokens();
        return false;
      }
      saveTokens(await res.json());
      return true;
    })
    .catch(() => false)
    .finally(() => {
      refreshPromise = null;
    });
  return refreshPromise;
}

async function toError(res) {
  let message = res.statusText || 'Request failed';
  let fields = null;
  try {
    const body = await res.json();
    if (body.error) message = body.error;
    if (body.fields) fields = body.fields;
  } catch {
    // the body was not JSON, keep the default message
  }
  return new ApiError(res.status, message, fields);
}

async function send(path, options = {}, canRetry = true) {
  const { method = 'GET', json, form, auth = true } = options;
  const headers = {};
  if (auth && accessToken) headers.Authorization = `Bearer ${accessToken}`;

  let body;
  if (json !== undefined) {
    headers['Content-Type'] = 'application/json';
    body = JSON.stringify(json);
  } else if (form) {
    body = form;
  }

  const res = await fetch(`/api${path}`, { method, headers, body });

  if (res.status === 401 && auth && canRetry && hasSession()) {
    if (await refreshSession()) return send(path, options, false);
  }
  if (!res.ok) throw await toError(res);
  return res;
}

export const get = (path, options) => send(path, options).then((r) => r.json());
export const post = (path, json, options) => send(path, { method: 'POST', json, ...options }).then((r) => r.json());
export const del = (path) => send(path, { method: 'DELETE' }).then((r) => r.json());
export const upload = (path, form) => send(path, { method: 'POST', form }).then((r) => r.json());
export const download = (path, options) => send(path, options).then((r) => r.blob());

export function saveBlob(blob, filename) {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  document.body.appendChild(link);
  link.click();
  link.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

export function formatSize(bytes) {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

export function formatDate(iso) {
  return iso ? new Date(iso).toLocaleString() : '';
}
