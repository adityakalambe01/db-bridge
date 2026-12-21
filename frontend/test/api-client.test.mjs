import test from "node:test";
import assert from "node:assert/strict";
import {
  classifyStatus,
  friendlyErrorMessage,
  isStale,
  paginate,
  redactErrorMessage,
} from "../src/lib/api-client.ts";

test("classifies HTTP error statuses accurately", () => {
  assert.equal(classifyStatus(401), "UNAUTHORIZED");
  assert.equal(classifyStatus(403), "FORBIDDEN");
  assert.equal(classifyStatus(404), "NOT_FOUND");
  assert.equal(classifyStatus(409), "CONFLICT");
  assert.equal(classifyStatus(400), "VALIDATION");
  assert.equal(classifyStatus(503), "SERVER");
});

test("redacts secrets from API error messages", () => {
  const raw = "Failed for postgres://alice:topsecret@db/app password=myPass token=\"abc\"";
  const redacted = redactErrorMessage(raw);
  assert.ok(!redacted.includes("topsecret"));
  assert.ok(!redacted.includes("myPass"));
  assert.ok(!redacted.includes("abc"));
  assert.ok(redacted.includes("[REDACTED]"));
});

test("produces safe friendly fallback messages", () => {
  assert.match(friendlyErrorMessage(401), /Authentication failed/i);
  assert.match(friendlyErrorMessage(403), /Permission denied/i);
  assert.match(friendlyErrorMessage(500), /Server error/i);
  assert.equal(friendlyErrorMessage(400, "Bad input password=leak"), "Bad input password=[REDACTED]");
});

test("paginates slices and clamps out-of-range pages", () => {
  const items = Array.from({ length: 25 }, (_, i) => i + 1);
  const first = paginate(items, 1, 10);
  assert.equal(first.totalPages, 3);
  assert.deepEqual(first.items, [1, 2, 3, 4, 5, 6, 7, 8, 9, 10]);

  const clamped = paginate(items, 99, 10);
  assert.equal(clamped.page, 3);
  assert.deepEqual(clamped.items, [21, 22, 23, 24, 25]);
});

test("detects stale cached timestamps", () => {
  assert.equal(isStale(null, 60_000, 100_000), false);
  assert.equal(isStale(90_000, 60_000, 100_000), false);
  assert.equal(isStale(10_000, 60_000, 100_000), true);
});
