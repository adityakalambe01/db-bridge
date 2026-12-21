export type ApiErrorKind =
  | "UNAUTHORIZED"
  | "FORBIDDEN"
  | "NOT_FOUND"
  | "CONFLICT"
  | "VALIDATION"
  | "SERVER"
  | "NETWORK"
  | "UNKNOWN";

const SECRET_PATTERN =
  /(password|passwd|secret|token|apikey|api_key)(["']?\s*[:=]\s*)(?:"[^"]*"|'[^']*'|\S+)|:\/\/[^/@\s:]+:[^/@\s]+@/gi;

export function redactErrorMessage(raw: string): string {
  return raw.replace(SECRET_PATTERN, (match, key, sep) => {
    if (key && sep) return `${key}${sep}[REDACTED]`;
    return "://[REDACTED]:[REDACTED]@";
  });
}

export class ApiError extends Error {
  readonly kind: ApiErrorKind;
  readonly status: number | null;

  constructor(message: string, kind: ApiErrorKind, status: number | null) {
    super(redactErrorMessage(message));
    this.name = "ApiError";
    this.kind = kind;
    this.status = status;
  }
}

export function classifyStatus(status: number): ApiErrorKind {
  if (status === 401) return "UNAUTHORIZED";
  if (status === 403) return "FORBIDDEN";
  if (status === 404) return "NOT_FOUND";
  if (status === 409) return "CONFLICT";
  if (status >= 400 && status < 500) return "VALIDATION";
  if (status >= 500) return "SERVER";
  return "UNKNOWN";
}

export function friendlyErrorMessage(status: number, serverMessage?: string): string {
  if (serverMessage && serverMessage.trim()) {
    return redactErrorMessage(serverMessage.trim());
  }
  if (status === 401) return "Authentication failed. Check your username and password.";
  if (status === 403) return "Permission denied for this operation.";
  if (status === 404) return "The requested resource was not found.";
  if (status === 409) return "Request conflicted with the current server state.";
  if (status >= 500) return "Server error while processing the request. Please retry.";
  return `Request failed (${status}).`;
}

export function encodeBasicAuth(username: string, password: string): string {
  const bytes = new TextEncoder().encode(`${username}:${password}`);
  let binary = "";
  for (const byte of bytes) {
    binary += String.fromCharCode(byte);
  }
  return btoa(binary);
}

export async function apiRequest<T>(
  path: string,
  options: {
    method?: string;
    username?: string;
    password?: string;
    body?: unknown;
    headers?: Record<string, string>;
  } = {}
): Promise<T> {
  const headers: Record<string, string> = {
    ...(options.body !== undefined ? { "Content-Type": "application/json" } : {}),
    ...(options.headers ?? {}),
  };
  if (options.username !== undefined && options.password !== undefined) {
    headers.Authorization = `Basic ${encodeBasicAuth(options.username, options.password)}`;
  }

  let response: Response;
  try {
    response = await fetch(path, {
      method: options.method ?? "GET",
      headers,
      body: options.body !== undefined ? JSON.stringify(options.body) : undefined,
    });
  } catch (err) {
    const detail = err instanceof Error ? err.message : "Network error";
    throw new ApiError(
      `Network error: could not reach the API (${detail}).`,
      "NETWORK",
      null
    );
  }

  if (!response.ok) {
    const body = await response.json().catch(() => null) as { message?: string } | null;
    throw new ApiError(
      friendlyErrorMessage(response.status, body?.message),
      classifyStatus(response.status),
      response.status
    );
  }

  if (response.status === 204) {
    return null as T;
  }
  return await response.json() as T;
}

export function paginate<T>(items: T[], page: number, pageSize: number): {
  items: T[];
  page: number;
  totalPages: number;
} {
  const safeSize = Math.max(1, pageSize);
  const totalPages = Math.max(1, Math.ceil(items.length / safeSize));
  const safePage = Math.min(Math.max(1, page), totalPages);
  const start = (safePage - 1) * safeSize;
  return {
    items: items.slice(start, start + safeSize),
    page: safePage,
    totalPages,
  };
}

export function isStale(loadedAtMs: number | null, maxAgeMs: number, nowMs = Date.now()): boolean {
  if (loadedAtMs === null) return false;
  return nowMs - loadedAtMs > maxAgeMs;
}
