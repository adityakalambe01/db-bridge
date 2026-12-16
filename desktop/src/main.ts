import { app, BrowserWindow, ipcMain, IpcMainInvokeEvent } from "electron";
import * as path from "node:path";
import { sameOrigin, validateHttpUrl } from "./security";
import { secureWebPreferences } from "./window-options";

const apiBaseUrl = process.env.DB_BRIDGE_API_URL ?? "http://127.0.0.1:8080";
const desktopUrl = process.env.DB_BRIDGE_DESKTOP_URL ?? "http://127.0.0.1:3000";

function createWindow(): void {
  const win = new BrowserWindow({
    width: 1280,
    height: 800,
    webPreferences: secureWebPreferences(path.join(__dirname, "preload.js"))
  });

  win.webContents.session.webRequest.onHeadersReceived((details, callback) => {
    const responseHeaders = details.responseHeaders ?? {};
    const hasContentSecurityPolicy = Object.keys(responseHeaders)
      .some((name) => name.toLowerCase() === "content-security-policy");
    if (details.resourceType !== "mainFrame" || hasContentSecurityPolicy) {
      callback({ responseHeaders });
      return;
    }
    callback({
      responseHeaders: {
        ...responseHeaders,
        "Content-Security-Policy": [
          `default-src 'self'; connect-src ${desktopUrl} ${apiBaseUrl}; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; frame-src 'none'; frame-ancestors 'none'`
        ]
      }
    });
  });

  win.webContents.setWindowOpenHandler(() => ({ action: "deny" }));
  win.webContents.on("will-attach-webview", (event) => event.preventDefault());
  win.webContents.on("will-navigate", (event, url) => {
    if (!sameOrigin(url, desktopUrl)) event.preventDefault();
  });
  void win.loadURL(desktopUrl);
}

ipcMain.handle("api:get-status", async (event) => {
  authorizeSender(event);
  const url = validateHttpUrl(`${apiBaseUrl}/api/v1/status`);
  if (!url) throw new Error("Invalid API base URL");
  const response = await fetch(url);
  if (!response.ok) throw new Error(`API returned ${response.status}`);
  return response.json();
});

function authorizeSender(event: IpcMainInvokeEvent): void {
  const frameUrl = event.senderFrame?.url ?? "";
  const allowed = validateHttpUrl(frameUrl);
  if (!allowed || !sameOrigin(frameUrl, desktopUrl)) {
    throw new Error("IPC request rejected from unapproved frame");
  }
}

function basicAuthorization(username: string, password: string): string {
  if (!username || !password) throw new Error("Credentials are required");
  return `Basic ${Buffer.from(`${username}:${password}`).toString("base64")}`;
}

async function accountRequest(
  event: IpcMainInvokeEvent,
  path: string,
  method: string,
  rawPayload: unknown
): Promise<unknown> {
  authorizeSender(event);
  const payload = validatePayload(rawPayload, method === "PUT");
  const url = validateHttpUrl(`${apiBaseUrl}${path}`);
  if (!url) throw new Error("Invalid API base URL");
  const response = await fetch(url, {
    method,
    headers: {
      Authorization: basicAuthorization(payload.username, payload.password),
      ...(payload.request ? { "Content-Type": "application/json" } : {})
    },
    body: payload.request ? JSON.stringify(payload.request) : undefined
  });
  if (!response.ok) throw new Error(`API returned ${response.status}`);
  return method === "DELETE" ? null : response.json();
}

ipcMain.handle("account:status", (event, payload) =>
  accountRequest(event, "/api/v1/account", "GET", payload));
ipcMain.handle("account:change", (event, payload) =>
  accountRequest(event, "/api/v1/account", "PUT", payload));
ipcMain.handle("account:sessions", (event, payload) =>
  accountRequest(event, "/api/v1/account/sessions", "DELETE", payload));

function validatePayload(
  value: unknown,
  requiresChange: boolean
): { username: string; password: string; request?: Record<string, string> } {
  if (!isRecord(value)
    || typeof value.username !== "string"
    || typeof value.password !== "string"
    || !value.username.trim()
    || value.username.length > 128
    || !value.password
    || value.password.length > 1024) {
    throw new Error("Invalid account request");
  }
  const allowedPayloadKeys = requiresChange
    ? ["username", "password", "request"]
    : ["username", "password"];
  if (Object.keys(value).some((key) => !allowedPayloadKeys.includes(key))) {
    throw new Error("Unsupported account request field");
  }
  if (!requiresChange) return { username: value.username, password: value.password };
  if (!isRecord(value.request)) throw new Error("Invalid account change request");
  const allowedChangeKeys = ["username", "newPassword", "confirmation", "currentPassword"];
  const rawRequest = value.request;
  const request: Record<string, string> = {};
  for (const [key, field] of Object.entries(rawRequest)) {
    if (!allowedChangeKeys.includes(key) || typeof field !== "string") {
      throw new Error("Invalid account change fields");
    }
    request[key] = field;
  }
  if (request.currentPassword !== value.password
    || (!request.username && !request.newPassword)) {
    throw new Error("Invalid account change fields");
  }
  return {
    username: value.username,
    password: value.password,
    request
  };
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

app.whenReady().then(createWindow);
app.on("activate", () => {
  if (BrowserWindow.getAllWindows().length === 0) createWindow();
});
