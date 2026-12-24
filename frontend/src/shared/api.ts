import { ApiError } from './errors';
import type { ApiErrorBody, LoginResponse } from './types';

const TOKEN_KEY = 'cinerent.token';
const REFRESH_KEY = 'cinerent.refresh';

/** Address of the API gateway; empty when NGINX or the Vite proxy serves /api from the same origin. */
const API_URL: string = import.meta.env.VITE_API_URL ?? '';

export const LOGIN_URL = `${import.meta.env.BASE_URL}login`;

export const getToken = (): string | null => localStorage.getItem(TOKEN_KEY);

/** Access token (15 min) and refresh token (NFR-09); null logs out. */
export function setTokens(token: string | null, refreshToken?: string): void {
  if (!token) {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(REFRESH_KEY);
    return;
  }
  localStorage.setItem(TOKEN_KEY, token);
  if (refreshToken) localStorage.setItem(REFRESH_KEY, refreshToken);
}

/** New access token for the stored refresh token; false when it is missing or expired. */
async function refresh(): Promise<boolean> {
  const refreshToken = localStorage.getItem(REFRESH_KEY);
  if (!refreshToken) return false;
  // no Authorization header: an expired access token would make Spring reject the request
  const response = await fetch(`${API_URL}/api/auth/refresh`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ refreshToken }),
  }).catch(() => null);
  if (!response?.ok) return false;
  setTokens(((await response.json()) as LoginResponse).token);
  return true;
}

/** Error code when the response has no API error body (e.g. 401 from Spring Security). */
const codeOf = (status: number) =>
  status === 401 ? 'INVALID_CREDENTIALS'
    : status === 403 ? 'FORBIDDEN'
      // NGINX limit on logins and registrations (IP report 15.3)
      : status === 429 ? 'TOO_MANY_REQUESTS'
        : 'DATABASE_ERROR';

export async function api<T>(path: string, init: RequestInit = {}, retried = false): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body) headers.set('Content-Type', 'application/json');
  const token = getToken();
  if (token) headers.set('Authorization', `Bearer ${token}`);

  const response = await fetch(`${API_URL}${path}`, { ...init, headers }).catch(() => {
    throw new ApiError(0, { code: 'NETWORK', detail: '', data: {} });
  });
  if (response.status === 401 && token) {
    // expired access token: renew it once, otherwise back to the login screen with a clean state
    if (!retried && (await refresh())) return api<T>(path, init, true);
    setTokens(null);
    window.location.assign(LOGIN_URL);
  }
  if (!response.ok) {
    const body = (await response.json().catch(() => null)) as ApiErrorBody | null;
    throw new ApiError(response.status,
      body?.code ? body : { code: codeOf(response.status), detail: response.statusText, data: {} });
  }
  // 204 from e.g. /api/auth/activate has no body to parse
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

export const post = <T>(path: string, body: unknown) =>
  api<T>(path, { method: 'POST', body: JSON.stringify(body) });
