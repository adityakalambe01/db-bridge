import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import test from "node:test";

test("frontend proxy configures baseline production security headers", () => {
  const proxyPath = path.resolve(import.meta.dirname, "../src/proxy.ts");
  const source = fs.readFileSync(proxyPath, "utf8");

  assert.match(source, /Content-Security-Policy/);
  assert.match(source, /X-Content-Type-Options["'],\s*["']nosniff/);
  assert.match(source, /X-Frame-Options["'],\s*["']DENY/);
  assert.match(source, /Referrer-Policy["'],\s*["']no-referrer/);
  assert.match(source, /Permissions-Policy/);
  assert.match(source, /frame-ancestors 'none'/);
});
