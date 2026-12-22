/** Fetch wrapper: JSON API + CSRF cookie/header + 401 redirect to login. */

export class ApiError extends Error {
  status: number;

  constructor(status: number, message: string) {
    super(message);
    this.status = status;
  }
}

function readCookie(name: string): string | null {
  const match = document.cookie
    .split('; ')
    .find((row) => row.startsWith(`${name}=`));
  return match ? decodeURIComponent(match.slice(name.length + 1)) : null;
}

function csrfToken(): string {
  return readCookie('XSRF-TOKEN') ?? '';
}

/** Fetches /api/auth/csrf once so the browser holds the XSRF-TOKEN cookie. */
export async function ensureCsrf(): Promise<void> {
  if (csrfToken()) {
    return;
  }
  try {
    await fetch('/api/auth/csrf', { credentials: 'same-origin' });
  } catch {
    // Backend not reachable; real requests will surface the error.
  }
}

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PATCH' | 'PUT' | 'DELETE';
  body?: unknown;
  formData?: FormData;
}

export async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const method = options.method ?? 'GET';
  const headers: Record<string, string> = {};
  let body: BodyInit | undefined;

  if (options.formData) {
    body = options.formData;
  } else if (options.body !== undefined) {
    headers['Content-Type'] = 'application/json';
    body = JSON.stringify(options.body);
  }
  if (method !== 'GET') {
    headers['X-XSRF-TOKEN'] = csrfToken();
  }

  const response = await fetch(path, { method, headers, body, credentials: 'same-origin' });

  if (response.status === 401 && !path.startsWith('/api/auth/')) {
    window.location.href = '/login';
    throw new ApiError(401, '未登录');
  }

  const text = await response.text();
  let payload: unknown = null;
  if (text) {
    try {
      payload = JSON.parse(text);
    } catch {
      payload = null;
    }
  }

  if (!response.ok) {
    const detail =
      (payload as { detail?: string } | null)?.detail ?? `请求失败（${response.status}）`;
    throw new ApiError(response.status, detail);
  }
  return payload as T;
}
