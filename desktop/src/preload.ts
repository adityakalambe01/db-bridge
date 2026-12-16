import { contextBridge, ipcRenderer } from "electron";

export interface DesktopApi {
  getStatus: () => Promise<unknown>;
  getAccountStatus: (username: string, password: string) => Promise<unknown>;
  changeAccount: (
    username: string,
    password: string,
    request: { username?: string; newPassword?: string; confirmation?: string }
  ) => Promise<unknown>;
  endSessions: (username: string, password: string) => Promise<unknown>;
}

const desktopApi: DesktopApi = {
  getStatus: () => ipcRenderer.invoke("api:get-status"),
  getAccountStatus: (username, password) =>
    ipcRenderer.invoke("account:status", { username, password }),
  changeAccount: (username, password, request) =>
    ipcRenderer.invoke("account:change", {
      username, password,
      request: { ...request, currentPassword: password }
    }),
  endSessions: (username, password) =>
    ipcRenderer.invoke("account:sessions", { username, password })
};

contextBridge.exposeInMainWorld("dbBridge", Object.freeze(desktopApi));
