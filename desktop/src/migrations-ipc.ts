import { ipcMain, IpcMainInvokeEvent } from "electron";
import { validateHttpUrl } from "./security";

const UUID_PATTERN = /^[0-9a-f-]{36}$/i;

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null && !Array.isArray(value);
}

function requireAuth(payload: unknown): { username: string; password: string } {
  if (!isRecord(payload)
    || typeof payload.username !== "string"
    || typeof payload.password !== "string"
    || !payload.username.trim()
    || payload.username.length > 128
    || !payload.password
    || payload.password.length > 1024) {
    throw new Error("Invalid migration request credentials");
  }
  return { username: payload.username, password: payload.password };
}

function requireJobId(payload: unknown): string {
  if (!isRecord(payload) || typeof payload.jobId !== "string"
    || !UUID_PATTERN.test(payload.jobId)) {
    throw new Error("Invalid migration job id");
  }
  return payload.jobId;
}

function basicAuth(username: string, password: string): string {
  return `Basic ${Buffer.from(`${username}:${password}`).toString("base64")}`;
}

export function registerMigrationsIpc(
  apiBaseUrl: string,
  authorizeSender: (event: IpcMainInvokeEvent) => void
): void {
  ipcMain.handle("migrations:list", async (event, payload: unknown) => {
    authorizeSender(event);
    const { username, password } = requireAuth(payload);
    const url = validateHttpUrl(`${apiBaseUrl}/api/v1/migrations/jobs`);
    if (!url) throw new Error("Invalid API base URL");
    const response = await fetch(url, {
      headers: { Authorization: basicAuth(username, password) }
    });
    if (!response.ok) throw new Error(`API returned ${response.status}`);
    return response.json();
  });

  ipcMain.handle("migrations:timing", async (event, payload: unknown) => {
    authorizeSender(event);
    const { username, password } = requireAuth(payload);
    const jobId = requireJobId(payload);
    const url = validateHttpUrl(`${apiBaseUrl}/api/v1/migrations/jobs/${jobId}/timing`);
    if (!url) throw new Error("Invalid API base URL");
    const response = await fetch(url, {
      headers: { Authorization: basicAuth(username, password) }
    });
    if (!response.ok) throw new Error(`API returned ${response.status}`);
    return response.json();
  });

  ipcMain.handle("migrations:events", async (event, payload: unknown) => {
    authorizeSender(event);
    const { username, password } = requireAuth(payload);
    const jobId = requireJobId(payload);
    const url = validateHttpUrl(`${apiBaseUrl}/api/v1/migrations/jobs/${jobId}/events`);
    if (!url) throw new Error("Invalid API base URL");
    const response = await fetch(url, {
      headers: { Authorization: basicAuth(username, password) }
    });
    if (!response.ok) throw new Error(`API returned ${response.status}`);
    return response.json();
  });

  ipcMain.handle("migrations:cancel", async (event, payload: unknown) => {
    authorizeSender(event);
    const { username, password } = requireAuth(payload);
    const jobId = requireJobId(payload);
    const url = validateHttpUrl(`${apiBaseUrl}/api/v1/migrations/jobs/${jobId}/cancel`);
    if (!url) throw new Error("Invalid API base URL");
    const response = await fetch(url, {
      method: "POST",
      headers: { Authorization: basicAuth(username, password) }
    });
    if (!response.ok) throw new Error(`API returned ${response.status}`);
    return response.json();
  });

  ipcMain.handle("migrations:summary", async (event, payload: unknown) => {
    authorizeSender(event);
    const { username, password } = requireAuth(payload);
    const params = new URLSearchParams();
    if (isRecord(payload)) {
      for (const key of ["status", "from", "to", "query"]) {
        const value = payload[key];
        if (typeof value === "string" && value.trim()) {
          params.set(key, value.trim());
        }
      }
    }
    const qs = params.toString() ? `?${params.toString()}` : "";
    const url = validateHttpUrl(`${apiBaseUrl}/api/v1/migrations/summary${qs}`);
    if (!url) throw new Error("Invalid API base URL");
    const response = await fetch(url, {
      headers: { Authorization: basicAuth(username, password) }
    });
    if (!response.ok) throw new Error(`API returned ${response.status}`);
    return response.json();
  });

  ipcMain.handle("migrations:report", async (event, payload: unknown) => {
    authorizeSender(event);
    const { username, password } = requireAuth(payload);
    const jobId = requireJobId(payload);
    const format = isRecord(payload) && payload.format === "csv" ? "csv" : "json";
    const url = validateHttpUrl(
      `${apiBaseUrl}/api/v1/migrations/jobs/${jobId}/report?format=${format}`);
    if (!url) throw new Error("Invalid API base URL");
    const response = await fetch(url, {
      headers: { Authorization: basicAuth(username, password) }
    });
    if (!response.ok) throw new Error(`API returned ${response.status}`);
    return format === "csv" ? response.text() : response.json();
  });
}
