// Header and cookie names shared with the BFF (see EdgeHeaders.java)
export const CSRF_COOKIE = 'XSRF-TOKEN';
export const CSRF_HEADER = 'X-XSRF-TOKEN';
export const CONTENT_TYPE_HEADER = 'Content-Type';
export const RETRY_AFTER_HEADER = 'Retry-After';
export const TRACE_ID_HEADER = 'X-Trace-Id';

const JSON_MEDIA_TYPE = 'application/json';
const SESSION_PATH = '/bff/session';
const SAFE_METHODS = new Set(['GET', 'HEAD', 'OPTIONS']);

export class ApiError extends Error {
  readonly status: number;
  readonly detail?: string;
  readonly retryAfterSeconds?: number;
  readonly traceId?: string;

  constructor(status: number, detail: string | undefined, headers: Headers) {
    super(detail ?? `Request failed with status ${status}`);
    this.status = status;
    this.detail = detail;
    const retryAfter = headers.get(RETRY_AFTER_HEADER);
    this.retryAfterSeconds = retryAfter ? Number(retryAfter) : undefined;
    this.traceId = headers.get(TRACE_ID_HEADER) ?? undefined;
  }
}

function readCookie(name: string): string | undefined {
  return document.cookie
    .split('; ')
    .find((entry) => entry.startsWith(`${name}=`))
    ?.slice(name.length + 1);
}

/** The BFF issues the CSRF cookie on any request; make one if the app has none yet. */
async function csrfToken(): Promise<string | undefined> {
  if (!readCookie(CSRF_COOKIE)) {
    await fetch(SESSION_PATH, { credentials: 'same-origin' });
  }
  return readCookie(CSRF_COOKIE);
}

export async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const method = (init.method ?? 'GET').toUpperCase();
  const headers = new Headers(init.headers);
  if (init.body) {
    headers.set(CONTENT_TYPE_HEADER, JSON_MEDIA_TYPE);
  }
  if (!SAFE_METHODS.has(method)) {
    const token = await csrfToken();
    if (token) {
      headers.set(CSRF_HEADER, decodeURIComponent(token));
    }
  }

  const response = await fetch(path, { ...init, method, headers, credentials: 'same-origin' });
  if (!response.ok) {
    const problem = await response.json().catch(() => undefined);
    throw new ApiError(response.status, problem?.detail, response.headers);
  }
  return response.status === 204 ? (undefined as T) : ((await response.json()) as T);
}
