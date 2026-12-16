import { app, BrowserWindow, ipcMain, IpcMainInvokeEvent } from "electron";
import { browserSecurity, sameOrigin, validateHttpUrl } from "./security";

const apiBaseUrl = process.env.DB_BRIDGE_API_URL ?? "http://127.0.0.1:8080";
const desktopUrl = process.env.DB_BRIDGE_DESKTOP_URL ?? "http://127.0.0.1:3000";

function createWindow(): void {
  const win = new BrowserWindow({
    width: 1280,
    height: 800,
    webPreferences: browserSecurity
  });

  win.webContents.session.webRequest.onHeadersReceived((details, callback) => {
    callback({
      responseHeaders: {
        ...details.responseHeaders,
        "Content-Security-Policy": [
          `default-src 'self'; connect-src ${desktopUrl} ${apiBaseUrl}; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:`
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

ipcMain.handle("api:get-status", async () => {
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
  payload?: { username: string; password: string; request?: unknown }
): Promise<unknown> {
  authorizeSender(event);
  if (!payload) throw new Error("Invalid account request");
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

app.whenReady().then(createWindow);
app.on("activate", () => {
  if (BrowserWindow.getAllWindows().length === 0) createWindow();
});
