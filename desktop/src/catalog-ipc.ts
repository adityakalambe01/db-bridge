import { ipcMain, IpcMainInvokeEvent } from "electron";
import { validateHttpUrl } from "./security";

export function registerCatalogIpc(
  apiBaseUrl: string,
  authorizeSender: (event: IpcMainInvokeEvent) => void
): void {
  ipcMain.handle("catalog:list", async (event, family?: unknown) => {
    authorizeSender(event);
    const query = typeof family === "string" && family.trim()
      ? `?family=${encodeURIComponent(family.trim())}`
      : "";
    const url = validateHttpUrl(`${apiBaseUrl}/api/v1/catalog${query}`);
    if (!url) throw new Error("Invalid API base URL");
    const response = await fetch(url);
    if (!response.ok) throw new Error(`API returned ${response.status}`);
    return response.json();
  });

  ipcMain.handle("sql:profiles", async (event, phase?: unknown) => {
    authorizeSender(event);
    const query = typeof phase === "string" && phase.trim()
      ? `?phase=${encodeURIComponent(phase.trim())}`
      : "";
    const url = validateHttpUrl(`${apiBaseUrl}/api/v1/sql/profiles${query}`);
    if (!url) throw new Error("Invalid API base URL");
    const response = await fetch(url);
    if (!response.ok) throw new Error(`API returned ${response.status}`);
    return response.json();
  });

  ipcMain.handle("nosql:profiles", async (event, phase?: unknown, family?: unknown) => {
    authorizeSender(event);
    const params = new URLSearchParams();
    if (typeof phase === "string" && phase.trim()) params.set("phase", phase.trim());
    if (typeof family === "string" && family.trim()) params.set("family", family.trim());
    const query = params.toString() ? `?${params.toString()}` : "";
    const url = validateHttpUrl(`${apiBaseUrl}/api/v1/nosql/profiles${query}`);
    if (!url) throw new Error("Invalid API base URL");
    const response = await fetch(url);
    if (!response.ok) throw new Error(`API returned ${response.status}`);
    return response.json();
  });

  ipcMain.handle("compatibility:check", async (event, request: unknown) => {
    authorizeSender(event);
    if (!request || typeof request !== "object" || Array.isArray(request)) {
      throw new Error("Compatibility request must be an object");
    }
    const url = validateHttpUrl(`${apiBaseUrl}/api/v1/compatibility/check`);
    if (!url) throw new Error("Invalid API base URL");
    const response = await fetch(url, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(request)
    });
    if (!response.ok) throw new Error(`API returned ${response.status}`);
    return response.json();
  });

  ipcMain.handle("sql2nosql:validation-report", async (event, payload: unknown) => {
    authorizeSender(event);
    if (!payload || typeof payload !== "object" || Array.isArray(payload)) {
      throw new Error("Validation report payload must be an object");
    }
    const { report, format } = payload as { report?: unknown; format?: unknown };
    const fmt = format === "csv" ? "csv" : "json";
    const url = validateHttpUrl(`${apiBaseUrl}/api/v1/sql-to-nosql/validation-report?format=${fmt}`);
    if (!url) throw new Error("Invalid API base URL");
    const response = await fetch(url, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(report)
    });
    if (!response.ok) throw new Error(`API returned ${response.status}`);
    return fmt === "csv" ? response.text() : response.json();
  });
}
