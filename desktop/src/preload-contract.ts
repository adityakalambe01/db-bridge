export const ipcChannels = [
  "api:get-status",
  "account:status",
  "account:change",
  "account:sessions",
  "connections:list",
  "connections:create",
  "connections:test",
  "connections:discover",
  "connections:update",
  "connections:delete",
  "migrations:list",
  "migrations:timing",
  "migrations:events",
  "migrations:cancel",
  "migrations:summary",
  "migrations:report",
  "catalog:list",
  "sql:profiles",
  "nosql:profiles",
  "compatibility:check",
  "sql2nosql:validation-report"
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
  listConnections: (username: string, password: string) => Promise<unknown>;
  createConnection: (
    username: string,
    password: string,
    request: Record<string, unknown>
  ) => Promise<unknown>;
  testConnection: (
    username: string,
    password: string,
    id: string
  ) => Promise<unknown>;
  discoverSchema: (
    username: string,
    password: string,
    id: string
  ) => Promise<unknown>;
  updateConnection: (
    username: string,
    password: string,
    id: string,
    request: Record<string, unknown>
  ) => Promise<unknown>;
  deleteConnection: (
    username: string,
    password: string,
    id: string
  ) => Promise<unknown>;
  listMigrationJobs: (username: string, password: string) => Promise<unknown>;
  getMigrationTiming: (
    username: string,
    password: string,
    jobId: string
  ) => Promise<unknown>;
  listMigrationEvents: (
    username: string,
    password: string,
    jobId: string
  ) => Promise<unknown>;
  cancelMigrationJob: (
    username: string,
    password: string,
    jobId: string
  ) => Promise<unknown>;
  getMigrationSummary: (
    username: string,
    password: string,
    filters?: { status?: string; from?: string; to?: string; query?: string }
  ) => Promise<unknown>;
  getMigrationReport: (
    username: string,
    password: string,
    jobId: string,
    format?: "json" | "csv"
  ) => Promise<unknown>;
  listCatalog: (family?: string) => Promise<unknown>;
  listSqlProfiles: (phase?: string) => Promise<unknown>;
  listNoSqlProfiles: (phase?: string, family?: string) => Promise<unknown>;
  checkCompatibility: (request: Record<string, unknown>) => Promise<unknown>;
  exportValidationReport: (
    report: Record<string, unknown>,
    format?: "json" | "csv"
  ) => Promise<unknown>;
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
    },
    listConnections: (username, password) => {
      requireCredentials(username, password);
      return invoke("connections:list", { username, password });
    },
    createConnection: (username, password, request) => {
      requireCredentials(username, password);
      if (!request || typeof request !== "object" || Array.isArray(request)) {
        throw new Error("Connection configuration must be an object");
      }
      return invoke("connections:create", { username, password, request });
    },
    testConnection: (username, password, id) => {
      requireCredentials(username, password);
      return invoke("connections:test", { username, password, id });
    },
    discoverSchema: (username, password, id) => {
      requireCredentials(username, password);
      return invoke("connections:discover", { username, password, id });
    },
    updateConnection: (username, password, id, request) => {
      requireCredentials(username, password);
      if (!request || typeof request !== "object" || Array.isArray(request)) {
        throw new Error("Connection configuration must be an object");
      }
      return invoke("connections:update", { username, password, id, request });
    },
    deleteConnection: (username, password, id) => {
      requireCredentials(username, password);
      return invoke("connections:delete", { username, password, id });
    },
    listMigrationJobs: (username, password) => {
      requireCredentials(username, password);
      return invoke("migrations:list", { username, password });
    },
    getMigrationTiming: (username, password, jobId) => {
      requireCredentials(username, password);
      return invoke("migrations:timing", { username, password, jobId });
    },
    listMigrationEvents: (username, password, jobId) => {
      requireCredentials(username, password);
      return invoke("migrations:events", { username, password, jobId });
    },
    cancelMigrationJob: (username, password, jobId) => {
      requireCredentials(username, password);
      return invoke("migrations:cancel", { username, password, jobId });
    },
    getMigrationSummary: (username, password, filters = {}) => {
      requireCredentials(username, password);
      return invoke("migrations:summary", { username, password, ...filters });
    },
    getMigrationReport: (username, password, jobId, format = "json") => {
      requireCredentials(username, password);
      return invoke("migrations:report", { username, password, jobId, format });
    },
    listCatalog: (family) => invoke("catalog:list", family),
    listSqlProfiles: (phase) => invoke("sql:profiles", phase),
    listNoSqlProfiles: (phase, family) => invoke("nosql:profiles", phase, family),
    checkCompatibility: (request) => {
      if (!request || typeof request !== "object" || Array.isArray(request)) {
        throw new Error("Compatibility request must be an object");
      }
      return invoke("compatibility:check", request);
    },
    exportValidationReport: (report, format = "json") => {
      if (!report || typeof report !== "object" || Array.isArray(report)) {
        throw new Error("Validation report must be an object");
      }
      return invoke("sql2nosql:validation-report", { report, format });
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
