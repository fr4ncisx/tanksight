import { afterEach, describe, expect, it, mock, spyOn } from 'bun:test';
import { ApiError, apiFetch, readCookie } from '../../src/api/client';

afterEach(() => {
  mock.restore();
  mock.clearAllMocks();
  document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
});

describe('api client', () => {
  it('reads encoded cookies and returns null when absent', () => {
    expect(readCookie('XSRF-TOKEN')).toBeNull();
    document.cookie = 'XSRF-TOKEN=abc%20123; path=/';
    expect(readCookie('XSRF-TOKEN')).toBe('abc 123');
  });

  it('sends CSRF header and Content-Type on mutations and handles 204', async () => {
    document.cookie = 'XSRF-TOKEN=csrf-xyz; path=/';
    const fetchSpy = spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      new Response(null, { status: 204 })
    );

    const result = await apiFetch<void>('/api/v1/auth/logout', {
      method: 'POST',
      body: JSON.stringify({ ok: true })
    });

    expect(result).toBeUndefined();
    const [, init] = fetchSpy.mock.calls[0];
    const headers = init?.headers as Headers;
    expect(headers.get('X-XSRF-TOKEN')).toBe('csrf-xyz');
    expect(headers.get('Content-Type')).toBe('application/json');
  });

  it('refreshes once on 401 and retries original request', async () => {
    document.cookie = 'XSRF-TOKEN=csrf-1; path=/';
    const fetchSpy = spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(new Response('{}', { status: 401 }))
      .mockResolvedValueOnce(new Response('{}', { status: 200 }))
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ ok: true }), {
          status: 200,
          headers: { 'Content-Type': 'application/json' }
        })
      );

    const data = await apiFetch<{ ok: boolean }>('/api/v1/citizen/complaints');
    expect(data).toEqual({ ok: true });
    expect(fetchSpy).toHaveBeenCalledTimes(3);
    expect(fetchSpy.mock.calls[1][0]).toBe('/api/v1/auth/refresh');
  });

  it('throws ApiError from ProblemDetails JSON or statusText fallback when refresh fails', async () => {
    spyOn(globalThis, 'fetch')
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ code: 'INVALID_INPUT', detail: 'Dato inválido' }), {
          status: 400
        })
      )
      .mockResolvedValueOnce(new Response('{}', { status: 401 }))
      .mockRejectedValueOnce(new Error('network down'))
      .mockResolvedValueOnce(new Response('not-json', { status: 500, statusText: 'Server Boom' }));

    await expect(apiFetch('/api/v1/public/overview')).rejects.toMatchObject({
      name: 'Error',
      status: 400,
      code: 'INVALID_INPUT',
      message: 'Dato inválido'
    });

    await expect(apiFetch('/api/v1/operator/alerts')).rejects.toBeInstanceOf(ApiError);

    await expect(apiFetch('/api/v1/public/zones')).rejects.toMatchObject({
      status: 500,
      code: 'HTTP_ERROR',
      message: 'Server Boom'
    });
  });

  it('skips refresh on login endpoint', async () => {
    const fetchSpy = spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      new Response('', { status: 401 })
    );

    await expect(apiFetch('/api/v1/auth/login', { method: 'POST' })).rejects.toMatchObject({
      status: 401,
      message: 'Error HTTP 401'
    });
    expect(fetchSpy).toHaveBeenCalledTimes(1);
  });
});
