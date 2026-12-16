import { createBasicAuthorization } from "./basic-auth";

export interface AccountStatus {
  username: string;
  passwordChangeRequired: boolean;
  enabled: boolean;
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

const apiBaseUrl =
  process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://127.0.0.1:8080";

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
    : await sendRequest("/api/v1/account", username, password, request);
  return readStatus(result);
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
    /[^A-Za-z0-9]/.test(password)
  ].filter(Boolean).length;
  if (classes < 3) return "Use at least three character classes.";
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
  const response = await fetch(`${apiBaseUrl}${path}`, {
    method,
    headers: {
      Authorization: createBasicAuthorization(username, password),
      ...(body ? { "Content-Type": "application/json" } : {})
    },
    body: body ? JSON.stringify({ ...body, currentPassword: password }) : undefined
  });
  if (!response.ok) {
    throw new Error(`Account request failed (${response.status})`);
  }
  return method === "DELETE" ? undefined : response.json();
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
    enabled: value.enabled
  };
}
