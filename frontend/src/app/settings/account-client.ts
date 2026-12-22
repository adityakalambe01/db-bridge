import { createBasicAuthorization } from "./basic-auth";

export interface AccountStatus {
  username: string;
  passwordChangeRequired: boolean;
  enabled: boolean;
}

export interface AccountSummary {
  id: string;
  username: string;
  role: string;
  enabled: boolean;
  passwordChangeRequired: boolean;
  createdAt: string;
}

interface DesktopBridge {
  getAccountStatus(username: string, password: string): Promise<unknown>;
  changeAccount(
    username: string,
    password: string,
    request: { username?: string; newPassword?: string; confirmation?: string }
  ): Promise<unknown>;
  endSessions(username: string, password: string): Promise<unknown>;
}

declare global {
  interface Window {
    dbBridge?: DesktopBridge;
  }
}

export async function getAccountStatus(
  username: string,
  password: string
): Promise<AccountStatus> {
  const result = window.dbBridge
    ? await window.dbBridge.getAccountStatus(username, password)
    : await sendRequest("/api/v1/account", username, password);
  return readStatus(result);
}

export async function changeAccount(
  username: string,
  password: string,
  request: { username?: string; newPassword?: string; confirmation?: string }
): Promise<AccountStatus> {
  const result = window.dbBridge
    ? await window.dbBridge.changeAccount(username, password, request)
    : await sendRequest("/api/v1/account", username, password, {
      ...request,
      currentPassword: password,
    }, "PUT");
  return readStatus(result);
}

export async function listAccounts(
  username: string,
  password: string
): Promise<AccountSummary[]> {
  const result = await sendRequest("/api/v1/account/users", username, password, undefined, "GET");
  return Array.isArray(result) ? (result as AccountSummary[]) : [];
}

export async function createAccount(
  username: string,
  password: string,
  request: { username: string; password: string; confirmation: string; role: string }
): Promise<AccountSummary> {
  const result = await sendRequest("/api/v1/account/users", username, password, request, "POST");
  return result as AccountSummary;
}

export async function deleteAccount(
  username: string,
  password: string,
  targetUsername: string
): Promise<void> {
  await sendRequest(
    `/api/v1/account/users/${encodeURIComponent(targetUsername)}`,
    username,
    password,
    undefined,
    "DELETE"
  );
}

export async function clearLocalCredentials(
  username: string,
  password: string
): Promise<void> {
  if (window.dbBridge) {
    await window.dbBridge.endSessions(username, password);
    return;
  }
  await sendRequest("/api/v1/account/sessions", username, password, undefined, "DELETE");
}

export function passwordValidationError(
  password: string,
  confirmation: string
): string | null {
  if (password.length < 12) return "Password must contain at least 12 characters.";
  const classes = [
    /[a-z]/.test(password),
    /[A-Z]/.test(password),
    /[0-9]/.test(password),
    /[^A-Za-z0-9]/.test(password),
  ].filter(Boolean).length;
  if (classes < 3) return "Use at least 3 of: lowercase, uppercase, number, symbol.";
  if (password !== confirmation) return "Password confirmation does not match.";
  return null;
}

async function sendRequest(
  path: string,
  username: string,
  password: string,
  body?: Record<string, string | undefined>,
  method = body ? "PUT" : "GET"
): Promise<unknown> {
  const response = await fetch(path, {
    method,
    headers: {
      Authorization: createBasicAuthorization(username, password),
      ...(body ? { "Content-Type": "application/json" } : {}),
    },
    body: body ? JSON.stringify(body) : undefined,
  });
  if (!response.ok) {
    const payload = (await response.json().catch(() => null)) as { message?: string } | null;
    if (payload?.message) {
      throw new Error(payload.message);
    }
    if (response.status === 401) throw new Error("Invalid username or password.");
    if (response.status === 403) throw new Error("Permission denied or password rotation required.");
    throw new Error(`Account request failed (${response.status}).`);
  }
  return method === "DELETE" || response.status === 204 ? undefined : response.json();
}

function readStatus(value: unknown): AccountStatus {
  if (typeof value !== "object" || value === null
    || !("username" in value) || typeof value.username !== "string"
    || !("passwordChangeRequired" in value)
    || typeof value.passwordChangeRequired !== "boolean"
    || !("enabled" in value) || typeof value.enabled !== "boolean") {
    throw new Error("The account API returned an invalid status response.");
  }
  return {
    username: value.username,
    passwordChangeRequired: value.passwordChangeRequired,
    enabled: value.enabled,
  };
}
