const test = require("node:test");
const assert = require("node:assert/strict");
const {
  browserSecurity,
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
  assert.deepEqual(calls.map(([channel]) => channel), [
    "api:get-status",
    "account:status",
    "account:change",
    "account:sessions"
  ]);
  assert.deepEqual([...ipcChannels], [
    "api:get-status",
    "account:status",
    "account:change",
    "account:sessions"
  ]);
  assert.throws(() => api.getAccountStatus("", "secret"));
  assert.throws(() =>
    api.changeAccount("admin", "secret", { unexpected: "field" }));
});
