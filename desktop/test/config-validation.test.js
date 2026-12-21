const test = require("node:test");
const assert = require("node:assert/strict");
const {
  validateApiEndpoint,
  sanitizeImportedConfig
} = require("../dist/config-validation.js");

test("enforces HTTPS for remote API endpoints and allows loopback HTTP", () => {
  assert.equal(validateApiEndpoint("https://api.example.com:8443").protocol, "https:");
  assert.equal(validateApiEndpoint("http://127.0.0.1:8080").hostname, "127.0.0.1");
  assert.equal(validateApiEndpoint("http://localhost:8080").hostname, "localhost");
  assert.throws(() => validateApiEndpoint("http://api.example.com:8080"), /https:\/\//);
  assert.throws(() => validateApiEndpoint("file:///etc/passwd"));
});

test("sanitizes imported config and rejects invalid or oversized payloads", () => {
  const clean = sanitizeImportedConfig(JSON.stringify({
    apiUrl: "https://api.example.com",
    password: "secret-value",
    nested: { token: "abc", region: "us-east-1" },
    items: [{ apiKey: "k1", name: "primary" }]
  }));
  assert.equal(clean.apiUrl, "https://api.example.com");
  assert.equal(clean.password, "[REDACTED]");
  assert.equal(clean.nested.token, "[REDACTED]");
  assert.equal(clean.nested.region, "us-east-1");
  assert.equal(clean.items[0].apiKey, "[REDACTED]");
  assert.equal(clean.items[0].name, "primary");

  assert.throws(() => sanitizeImportedConfig("not json"));
  assert.throws(() => sanitizeImportedConfig("[]"));
  assert.throws(() => sanitizeImportedConfig(JSON.stringify({ blob: "x".repeat(70_000) })));
});
