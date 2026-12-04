import { ApiError } from './errors';
import type { ApiErrorBody } from './types';

const TOKEN_KEY = 'cinerent.token';

export const getToken = (): string | null => localStorage.getItem(TOKEN_KEY);

export function setToken(token: string | null): void {
  if (token) localStorage.setItem(TOKEN_KEY, token);
  else localStorage.removeItem(TOKEN_KEY);
}

/** Error code when the response has no API error body (e.g. 401 from Spring Security). */
const codeOf = (status: number) =>
  status === 401 ? 'INVALID_CREDENTIALS' : status === 403 ? 'FORBIDDEN' : 'DATABASE_ERROR';

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body) headers.set('Content-Type', 'application/json');
  const token = getToken();
  if (token) headers.set('Authorization', `Bearer ${token}`);

  const response = await fetch(path, { ...init, headers }).catch(() => {
    throw new ApiError(0, { code: 'NETWORK', detail: '', data: {} });
  });
  if (response.status === 401 && token) {
    // expired token: back to the login screen with a clean state
    setToken(null);
    window.location.assign('/login');
  }
  if (!response.ok) {
    const body = (await response.json().catch(() => null)) as ApiErrorBody | null;
    throw new ApiError(response.status,
      body?.code ? body : { code: codeOf(response.status), detail: response.statusText, data: {} });
  }
  return (await response.json()) as T;
}

export const post = <T>(path: string, body: unknown) =>
  api<T>(path, { method: 'POST', body: JSON.stringify(body) });
