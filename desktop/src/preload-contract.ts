export const ipcChannels = [
  "api:get-status",
  "account:status",
  "account:change",
  "account:sessions"
] as const;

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

type Invoke = (channel: string, ...args: unknown[]) => Promise<unknown>;

export function createDesktopApi(invoke: Invoke): DesktopApi {
  const api: DesktopApi = {
    getStatus: () => invoke("api:get-status"),
    getAccountStatus: (username, password) => {
      requireCredentials(username, password);
      return invoke("account:status", { username, password });
    },
    changeAccount: (username, password, request) => {
      requireCredentials(username, password);
      if (!request || typeof request !== "object" || Array.isArray(request)) {
        throw new Error("Account changes must be an object");
      }
      const allowedKeys = new Set(["username", "newPassword", "confirmation"]);
      if (Object.keys(request).some((key) => !allowedKeys.has(key))) {
        throw new Error("Unsupported account change field");
      }
      for (const value of Object.values(request)) {
        if (typeof value !== "string") {
          throw new Error("Account change fields must be strings");
        }
      }
      if (!request.username && !request.newPassword) {
        throw new Error("Specify a username or password change");
      }
      return invoke("account:change", {
        username,
        password,
        request: { ...request, currentPassword: password }
      });
    },
    endSessions: (username, password) => {
      requireCredentials(username, password);
      return invoke("account:sessions", { username, password });
    }
  };
  return Object.freeze(api);
}

function requireCredentials(username: string, password: string): void {
  if (!username.trim() || username.length > 128) {
    throw new Error("A valid username is required");
  }
  if (!password || password.length > 1024) {
    throw new Error("A valid password is required");
  }
}
