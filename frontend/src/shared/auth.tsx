import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import type { ReactNode } from 'react';
import { api, getToken, post, setToken, setUnauthorizedHandler } from './api';
import type { AppUser, LoginResponse, Role } from './types';

interface AuthState {
  user: AppUser | null;
  loading: boolean;
  login: (login: string, password: string, companyId?: number) => Promise<AppUser>;
  logout: () => void;
  hasRole: (role: Role) => boolean;
}

const AuthContext = createContext<AuthState | null>(null);

/** Higher employee roles include the lower ones (as in the backend). */
const INCLUDED: Record<Role, Role[]> = {
  COMPANY_ADMIN: ['COMPANY_ADMIN', 'STORE_MANAGER', 'CLERK'],
  STORE_MANAGER: ['STORE_MANAGER', 'CLERK'],
  CLERK: ['CLERK'],
  CUSTOMER: ['CUSTOMER'],
  PLATFORM_OPERATOR: ['PLATFORM_OPERATOR'],
};

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<AppUser | null>(null);
  const [loading, setLoading] = useState<boolean>(() => getToken() !== null);

  const logout = useCallback(() => {
    setToken(null);
    setUser(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(logout);
    if (!getToken()) return;
    api<AppUser>('/api/auth/me')
      .then(setUser)
      .catch(() => logout())
      .finally(() => setLoading(false));
  }, [logout]);

  const login = useCallback(async (loginName: string, password: string, companyId?: number) => {
    const response = await post<LoginResponse>('/api/auth/login', { login: loginName, password, companyId });
    setToken(response.token);
    setUser(response.user);
    return response.user;
  }, []);

  const value = useMemo<AuthState>(() => ({
    user,
    loading,
    login,
    logout,
    hasRole: (role: Role) => (user ? INCLUDED[user.role].includes(role) : false),
  }), [user, loading, login, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthState {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth outside AuthProvider');
  return ctx;
}

/** Start page of a user after login. */
export function homeOf(user: AppUser): string {
  switch (user.role) {
    case 'PLATFORM_OPERATOR':
      return '/operator';
    case 'CUSTOMER':
      return `/portal/${user.companyId}`;
    default:
      return '/counter';
  }
}
