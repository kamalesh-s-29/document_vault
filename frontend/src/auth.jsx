import { createContext, useContext, useEffect, useState } from 'react';
import * as api from './api.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  // On page load, use the saved refresh token to get back into the session.
  useEffect(() => {
    let active = true;
    (async () => {
      if (api.hasSession() && (await api.refreshSession())) {
        try {
          const me = await api.get('/me');
          if (active) setUser(me);
        } catch {
          api.clearTokens();
        }
      }
      if (active) setLoading(false);
    })();
    return () => {
      active = false;
    };
  }, []);

  async function login(email, password) {
    const tokens = await api.post('/auth/login', { email, password }, { auth: false });
    api.saveTokens(tokens);
    setUser(await api.get('/me'));
  }

  async function logout() {
    const refreshToken = api.getRefreshToken();
    try {
      if (refreshToken) await api.post('/auth/logout', { refreshToken }, { auth: false });
    } catch {
      // logging out locally is enough if the server cannot be reached
    }
    api.clearTokens();
    setUser(null);
  }

  return <AuthContext.Provider value={{ user, loading, login, logout }}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
