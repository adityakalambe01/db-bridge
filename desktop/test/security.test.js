const test = require("node:test");
const assert = require("node:assert/strict");
const {
  browserSecurity,
  isAllowedExternalUrl,
  sameOrigin,
  validateHttpUrl
} = require("../dist/security.js");
const { secureWebPreferences } = require("../dist/window-options.js");
const {
  createDesktopApi,
  ipcChannels
} = require("../dist/preload-contract.js");

test("requires Electron secure renderer defaults", () => {
  assert.deepEqual(browserSecurity, {
    contextIsolation: true,
    nodeIntegration: false,
    sandbox: true
  });

  test("attaches the preload script to secure renderer preferences", () => {
    assert.deepEqual(secureWebPreferences("/app/preload.js"), {
      ...browserSecurity,
      preload: "/app/preload.js"
    });
    assert.throws(() => secureWebPreferences(" "));
  });
});

test("allows only HTTP and HTTPS external values", () => {
  assert.equal(validateHttpUrl("https://example.com")?.protocol, "https:");
  assert.equal(validateHttpUrl("file:///tmp/private") , null);
  assert.equal(validateHttpUrl("javascript:alert(1)") , null);
  assert.equal(isAllowedExternalUrl("https://docs.example.com/guide", ["docs.example.com"]), true);
  assert.equal(isAllowedExternalUrl("https://evil.example.com/guide", ["docs.example.com"]), false);
  assert.equal(isAllowedExternalUrl("javascript:alert(1)", ["docs.example.com"]), false);
});

test("normalizes root frame URLs to the configured origin", () => {
  assert.equal(sameOrigin(
    "http://127.0.0.1:3000/",
    "http://127.0.0.1:3000"
  ), true);
  assert.equal(sameOrigin(
    "http://127.0.0.1:3001/",
    "http://127.0.0.1:3000"
  ), false);
});

test("preload exposes only approved, validated IPC calls", async () => {
  const calls = [];
  const api = createDesktopApi(async (channel, ...args) => {
    calls.push([channel, ...args]);
    return null;
  });
  await api.getStatus();
  await api.getAccountStatus("admin", "secret");
  await api.changeAccount("admin", "secret", { newPassword: "next" });
  await api.endSessions("admin", "secret");
  await api.listConnections("admin", "secret");
  await api.createConnection("admin", "secret", {
    name: "Local source",
    connectorId: "postgresql"
  });
  await api.testConnection("admin", "secret", "00000000-0000-0000-0000-000000000001");
  await api.discoverSchema("admin", "secret", "00000000-0000-0000-0000-000000000001");
  await api.updateConnection("admin", "secret",
    "00000000-0000-0000-0000-000000000001", {
      name: "Updated",
      connectorId: "postgresql"
    });
  await api.deleteConnection("admin", "secret",
    "00000000-0000-0000-0000-000000000001");
  await api.listMigrationJobs("admin", "secret");
  await api.getMigrationTiming("admin", "secret",
    "00000000-0000-0000-0000-000000000002");
  await api.listMigrationEvents("admin", "secret",
    "00000000-0000-0000-0000-000000000002");
  await api.cancelMigrationJob("admin", "secret",
    "00000000-0000-0000-0000-000000000002");
  await api.getMigrationSummary("admin", "secret", { status: "COMPLETED" });
  await api.getMigrationReport("admin", "secret",
    "00000000-0000-0000-0000-000000000002", "csv");
  await api.listCatalog("SQL");
  await api.listSqlProfiles("SQL-P2");
  await api.listNoSqlProfiles("NOSQL-P2", "DOCUMENT");
  await api.checkCompatibility({ sourceFamily: "SQL", targetFamily: "DOCUMENT" });
  await api.exportValidationReport({ passed: true }, "csv");
  assert.deepEqual(calls.map(([channel]) => channel), [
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
  ]);
  assert.deepEqual([...ipcChannels], [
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
  ]);
  assert.throws(() => api.getAccountStatus("", "secret"));
  assert.throws(() =>
    api.changeAccount("admin", "secret", { unexpected: "field" }));
});
