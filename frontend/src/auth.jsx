import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, getToken, setToken } from './api.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [ready, setReady] = useState(!getToken());

  useEffect(() => {
    if (!getToken()) return;
    api
      .get('/auth/me')
      .then(setUser)
      .catch(() => setToken(null))
      .finally(() => setReady(true));
  }, []);

  useEffect(() => {
    const out = () => setUser(null);
    window.addEventListener('sujog:signed-out', out);
    return () => window.removeEventListener('sujog:signed-out', out);
  }, []);

  const accept = useCallback((res) => {
    setToken(res.token);
    setUser(res.user);
    return res.user;
  }, []);

  const value = useMemo(
    () => ({
      user,
      ready,
      login: async (email, password) => accept(await api.post('/auth/login', { email, password })),
      register: async (payload) => accept(await api.post('/auth/register', payload)),
      logout: () => {
        setToken(null);
        setUser(null);
      },
      can: {
        contribute: !!user && user.role !== 'STUDENT',
        moderate: !!user && (user.role === 'MODERATOR' || user.role === 'ADMIN'),
        admin: !!user && user.role === 'ADMIN',
      },
    }),
    [user, ready, accept],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}
