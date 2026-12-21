const test = require("node:test");
const assert = require("node:assert/strict");
const { SessionManager } = require("../dist/session-manager.js");

test("stores session in memory, expires automatically, and clears on logout", () => {
  const manager = new SessionManager(1000);
  assert.equal(manager.getActive(0), null);

  const session = manager.login("admin", "ephemeral-token", 100);
  assert.equal(session.username, "admin");
  assert.equal(manager.getActive(500)?.username, "admin");

  // Expired after maxAgeMs
  assert.equal(manager.getActive(1200), null);

  // Explicit logout clears immediately
  manager.login("admin", "second-token", 2000);
  assert.notEqual(manager.getActive(2001), null);
  manager.clear();
  assert.equal(manager.getActive(2001), null);

  // Rejects invalid inputs
  assert.throws(() => manager.login(" ", "token"));
  assert.throws(() => manager.login("admin", ""));
});
