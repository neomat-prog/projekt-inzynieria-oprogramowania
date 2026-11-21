import { ApiError } from './errors';
import type { ApiErrorBody } from './types';

const TOKEN_KEY = 'cinerent.token';

export function getToken(): string | null {
  try {
    return window.localStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function setToken(token: string | null): void {
  try {
    if (token) window.localStorage.setItem(TOKEN_KEY, token);
    else window.localStorage.removeItem(TOKEN_KEY);
  } catch {
    // private mode: the token lives only in memory of the AuthProvider
  }
}

/** Called on 401 so that the application can return to the login screen. */
let onUnauthorized: () => void = () => {};
export function setUnauthorizedHandler(handler: () => void): void {
  onUnauthorized = handler;
}

export async function api<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  if (init.body && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json');
  const token = getToken();
  if (token) headers.set('Authorization', `Bearer ${token}`);

  let response: Response;
  try {
    response = await fetch(path, { ...init, headers });
  } catch {
    throw new ApiError(0, { code: 'NETWORK', oracleCode: null, detail: '', data: {}, timestamp: '' });
  }

  if (response.status === 401 && token) onUnauthorized();
  if (!response.ok) {
    let body: ApiErrorBody;
    try {
      body = (await response.json()) as ApiErrorBody;
    } catch {
      body = { code: response.status === 403 ? 'FORBIDDEN' : 'DATABASE_ERROR',
        oracleCode: null, detail: response.statusText, data: {}, timestamp: '' };
    }
    if (!body.code) body.code = response.status === 401 ? 'INVALID_CREDENTIALS' : 'DATABASE_ERROR';
    throw new ApiError(response.status, body);
  }
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

export const post = <T>(path: string, body: unknown) =>
  api<T>(path, { method: 'POST', body: JSON.stringify(body) });
