import { contextBridge, ipcRenderer } from "electron";
import { createDesktopApi } from "./preload-contract";

contextBridge.exposeInMainWorld(
  "dbBridge",
  createDesktopApi((channel, ...args) => ipcRenderer.invoke(channel, ...args))
);
