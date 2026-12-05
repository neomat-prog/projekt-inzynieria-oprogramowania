import { createContext, use } from 'react';
import type { ReactNode } from 'react';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { api, getToken, LOGIN_URL, post, setTokens } from './api';
import type { AppUser, LoginResponse, Role } from './types';

interface AuthState {
  user: AppUser | null;
  loading: boolean;
  login: (login: string, password: string, companyId?: number) => Promise<AppUser>;
  logout: () => void;
  hasRole: (role: Role) => boolean;
}

const AuthContext = createContext<AuthState | null>(null);

/** The user comes from the login response, or from /api/auth/me for a token kept in localStorage. */
export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const me = useQuery({
    queryKey: ['me'],
    queryFn: () => api<AppUser>('/api/auth/me'),
    enabled: getToken() !== null,
    staleTime: Infinity,
    retry: false,
  });
  const user = me.data ?? null;

  const login = async (login: string, password: string, companyId?: number) => {
    const response = await post<LoginResponse>('/api/auth/login', { login, password, companyId });
    setTokens(response.token, response.refreshToken);
    queryClient.setQueryData(['me'], response.user);
    return response.user;
  };

  const logout = () => {
    setTokens(null);
    window.location.assign(LOGIN_URL);   // also drops every cached query of the previous user
  };

  const hasRole = (role: Role) => user?.roles.includes(role) ?? false;

  return <AuthContext value={{ user, loading: me.isLoading, login, logout, hasRole }}>{children}</AuthContext>;
}

export function useAuth(): AuthState {
  const auth = use(AuthContext);
  if (!auth) throw new Error('useAuth outside AuthProvider');
  return auth;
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
