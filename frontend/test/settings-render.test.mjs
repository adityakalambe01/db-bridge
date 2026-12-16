import { after, before, test } from "node:test";
import assert from "node:assert/strict";
import { createServer } from "node:net";
import { spawn } from "node:child_process";
import path from "node:path";

const frontendRoot = path.resolve(import.meta.dirname, "..");
let serverProcess;
let renderedPage;
let contentSecurityPolicy;
let serverOutput = "";

before(async () => {
  const port = await reservePort();
  serverProcess = spawn(
    process.execPath,
    [
      path.join(frontendRoot, "node_modules/next/dist/bin/next"),
      "start",
      "--hostname",
      "127.0.0.1",
      "--port",
      String(port)
    ],
    { cwd: frontendRoot, stdio: ["ignore", "pipe", "pipe"] }
  );
  serverProcess.stdout.on("data", (chunk) => serverOutput += chunk.toString());
  serverProcess.stderr.on("data", (chunk) => serverOutput += chunk.toString());
  const url = `http://127.0.0.1:${port}/settings`;
  const deadline = Date.now() + 30000;

  while (Date.now() < deadline) {
    if (serverProcess.exitCode !== null) {
      throw new Error(`Next server exited early: ${serverOutput}`);
    }
    try {
      const response = await fetch(url, { signal: AbortSignal.timeout(1000) });
      if (response.ok) {
        renderedPage = await response.text();
        contentSecurityPolicy = response.headers.get("content-security-policy");
        return;
      }
    } catch (error) {
      if (error.name !== "TimeoutError" && !(error instanceof TypeError)) {
        throw error;
      }
    }
    await new Promise((resolve) => setTimeout(resolve, 200));
  }
  throw new Error(`Next settings page did not start: ${serverOutput}`);
});

after(async () => {
  if (!serverProcess || serverProcess.exitCode !== null) return;
  serverProcess.kill();
  await new Promise((resolve) => serverProcess.once("exit", resolve));
});

test("renders masked account password fields without preset values", () => {
  const passwordInputs = [
    ...renderedPage.matchAll(/<input\b(?=[^>]*\btype="password")[^>]*>/g)
  ].map(([input]) => input);
  assert.equal(passwordInputs.length, 3);
  assert.ok(passwordInputs.every((input) => /\bvalue=""/.test(input)));
});

test("matches Next inline scripts to the response CSP nonce", () => {
  const nonce = contentSecurityPolicy?.match(
    /script-src[^;]*'nonce-([^']+)'/
  )?.[1];
  assert.ok(nonce, "response CSP must contain a script nonce");

  const scripts = [...renderedPage.matchAll(/<script\b([^>]*)>/g)]
    .map(([, attributes]) => attributes)
  assert.ok(scripts.length > 0, "Next response should contain script tags");
  assert.ok(scripts.every((attributes) => attributes.includes(`nonce="${nonce}"`)));
});

function reservePort() {
  return new Promise((resolve, reject) => {
    const server = createServer();
    server.once("error", reject);
    server.listen(0, "127.0.0.1", () => {
      const address = server.address();
      if (!address || typeof address === "string") {
        reject(new Error("Could not reserve a port for the settings test"));
        return;
      }
      server.close((error) => error ? reject(error) : resolve(address.port));
    });
  });
}
