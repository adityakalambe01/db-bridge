import test from "node:test";
import assert from "node:assert/strict";
import { createBasicAuthorization } from "../src/app/settings/basic-auth.js";

test("encodes Unicode Basic credentials as UTF-8 bytes", () => {
  const password = "DBBridge!Secure😀2026";
  const expected = Buffer.from(`admin:${password}`, "utf8").toString("base64");
  assert.equal(createBasicAuthorization("admin", password), `Basic ${expected}`);
});
