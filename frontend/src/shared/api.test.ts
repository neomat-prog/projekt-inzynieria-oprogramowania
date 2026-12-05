import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { api, getToken, setTokens } from './api';

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });

describe('api (NFR-09)', () => {
  const fetchMock = vi.fn();
  beforeEach(() => { vi.stubGlobal('fetch', fetchMock); });
  afterEach(() => { vi.unstubAllGlobals(); fetchMock.mockReset(); setTokens(null); });

  it('renews an expired access token with the refresh token and repeats the request', async () => {
    setTokens('expired', 'refresh-1');
    fetchMock
      .mockResolvedValueOnce(new Response(null, { status: 401 }))
      .mockResolvedValueOnce(json({ token: 'fresh', refreshToken: 'refresh-1' }))
      .mockResolvedValueOnce(json({ ok: true }));

    await expect(api('/api/auth/me')).resolves.toEqual({ ok: true });

    expect(getToken()).toBe('fresh');
    const [refreshUrl, refreshInit] = fetchMock.mock.calls[1];
    expect(refreshUrl).toBe('/api/auth/refresh');
    expect(JSON.parse(refreshInit.body as string)).toEqual({ refreshToken: 'refresh-1' });
    expect(new Headers(refreshInit.headers).has('Authorization')).toBe(false);
    expect(new Headers(fetchMock.mock.calls[2][1].headers).get('Authorization')).toBe('Bearer fresh');
  });
});
