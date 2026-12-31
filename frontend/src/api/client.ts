const REQUEST_TIMEOUT_MS = 8_000;

export function readCookie(name: string): string | null {
  const escaped = name.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
  const match = document.cookie.match(new RegExp(`(?:^|;\\s*)${escaped}=([^;]+)`));
  return match ? decodeURIComponent(match[1]) : null;
}

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

let refreshPromise: Promise<boolean> | null = null;

async function attemptRefresh(): Promise<boolean> {
  if (!refreshPromise) {
    const xsrf = readCookie('XSRF-TOKEN');
    const headers: Record<string, string> = {};
    if (xsrf) {
      headers['X-XSRF-TOKEN'] = xsrf;
    }
    refreshPromise = fetch('/api/v1/auth/refresh', {
      method: 'POST',
      credentials: 'same-origin',
      headers
    })
      .then((res) => res.ok)
      .catch(() => false)
      .finally(() => {
        refreshPromise = null;
      });
  }
  return refreshPromise;
}

export async function apiFetch<T>(
  path: string,
  options: RequestInit = {},
  retryOn401 = true
): Promise<T> {
  const method = (options.method ?? 'GET').toUpperCase();
  const headers = new Headers(options.headers);
  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (!['GET', 'HEAD', 'OPTIONS', 'TRACE'].includes(method)) {
    const xsrf = readCookie('XSRF-TOKEN');
    if (xsrf) {
      headers.set('X-XSRF-TOKEN', xsrf);
    }
  }

  const ownsController = !options.signal;
  const controller = ownsController ? new AbortController() : null;
  const timeoutId = controller
    ? setTimeout(() => controller.abort(), REQUEST_TIMEOUT_MS)
    : undefined;

  let response: Response;
  try {
    response = await fetch(path, {
      ...options,
      method,
      headers,
      signal: options.signal ?? controller?.signal,
      credentials: 'same-origin'
    });
  } catch (err) {
    if (
      err instanceof Error &&
      (err.name === 'AbortError' || err.name === 'TimeoutError')
    ) {
      throw new ApiError(504, 'REQUEST_TIMEOUT', 'La consulta excedió el tiempo de espera.');
    }
    throw err;
  } finally {
    if (timeoutId !== undefined) {
      clearTimeout(timeoutId);
    }
  }

  if (
    response.status === 401 &&
    retryOn401 &&
    !path.startsWith('/api/v1/auth/login') &&
    !path.startsWith('/api/v1/auth/refresh') &&
    !path.startsWith('/api/v1/public/')
  ) {
    const refreshed = await attemptRefresh();
    if (refreshed) {
      return apiFetch<T>(path, options, false);
    }
  }

  if (!response.ok) {
    let code = 'HTTP_ERROR';
    let detail = `Error HTTP ${response.status}`;
    try {
      const problem = await response.json();
      if (problem?.code) code = String(problem.code);
      if (problem?.detail) detail = String(problem.detail);
    } catch {
      detail = response.statusText || detail;
    }
    throw new ApiError(response.status, code, detail);
  }

  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}
