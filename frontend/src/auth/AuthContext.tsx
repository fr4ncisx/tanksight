import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { apiFetch, readCookie } from '../api/client';
import type { UserSummary } from '../types/identity';

interface AuthContextValue {
  user: UserSummary | null;
  loading: boolean;
  hasRole: (role: string) => boolean;
  refreshUser: (force?: boolean) => Promise<void>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<UserSummary | null>(null);
  const [loading, setLoading] = useState(true);

  const refreshUser = useCallback(async (force = false) => {
    if (!force && !readCookie('XSRF-TOKEN')) {
      setUser(null);
      setLoading(false);
      return;
    }
    try {
      const me = await apiFetch<UserSummary>('/api/v1/auth/me', {}, false);
      setUser(me);
    } catch {
      setUser(null);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void refreshUser();
  }, [refreshUser]);

  const logout = useCallback(async () => {
    try {
      await apiFetch<void>('/api/v1/auth/logout', { method: 'POST' }, false);
    } finally {
      setUser(null);
    }
  }, []);

  const hasRole = useCallback(
    (role: string) => Boolean(user?.roles?.includes(role)),
    [user]
  );

  return (
    <AuthContext.Provider value={{ user, loading, hasRole, refreshUser, logout }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
