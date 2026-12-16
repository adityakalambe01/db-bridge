const test = require("node:test");
const assert = require("node:assert/strict");
const {
  browserSecurity,
  sameOrigin,
  validateHttpUrl
} = require("../dist/security.js");

test("requires Electron secure renderer defaults", () => {
  assert.deepEqual(browserSecurity, {
    contextIsolation: true,
    nodeIntegration: false,
    sandbox: true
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
