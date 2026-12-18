const { spawn } = require("node:child_process");
const { createServer } = require("node:http");
const { randomBytes } = require("node:crypto");
const { readFile } = require("node:fs/promises");
const path = require("node:path");

const electron = require("electron");
const page = path.join(__dirname, "smoke.html");
const nonce = randomBytes(16).toString("base64");
const script = `
  const bridge = window.dbBridge;
  fetch('/smoke-success', {
    method: 'POST',
    headers: {'Content-Type': 'application/json'},
    body: JSON.stringify({
      bridgeAvailable: Boolean(bridge),
      methods: bridge ? Object.keys(bridge).sort() : [],
      storageEntries: localStorage.length
    })
  });
`;

let child;
let timer;
let finished = false;
const server = createServer(async (request, response) => {
  if (request.url === "/smoke-success" && request.method === "POST") {
    let body = "";
    for await (const chunk of request) body += chunk;
    const result = JSON.parse(body);
    const expected = [
      "changeAccount",
      "createConnection",
      "deleteConnection",
      "discoverSchema",
      "endSessions",
      "getAccountStatus",
      "getStatus",
      "listConnections",
      "testConnection",
      "updateConnection"
    ];
    if (!result.bridgeAvailable
      || JSON.stringify(result.methods) !== JSON.stringify(expected)
      || result.storageEntries !== 0) {
      finish(new Error("Electron renderer preload/security check failed"));
      response.writeHead(500).end();
      return;
    }
    response.writeHead(204).end();
    finish();
    return;
  }
  response.writeHead(200, {
    "Content-Type": "text/html",
    "Content-Security-Policy":
      `default-src 'self'; script-src 'self' 'nonce-${nonce}'; connect-src 'self'; object-src 'none'`
  });
  const html = await readFile(page, "utf8");
  response.end(html
    .replace("__CSP_NONCE__", nonce)
    .replace("__SMOKE_SCRIPT__", script));
});

function finish(error) {
  if (finished) return;
  finished = true;
  clearTimeout(timer);
  if (child && child.exitCode === null) child.kill();
  server.close(() => {
    if (error) {
      console.error(error.message);
      process.exitCode = 1;
    }
  });
}

server.listen(0, "127.0.0.1", () => {
  const address = server.address();
  if (!address || typeof address === "string") {
    finish(new Error("Could not start Electron smoke server"));
    return;
  }
  child = spawn("xvfb-run", ["-a", electron, "."], {
    env: {
      ...process.env,
      DB_BRIDGE_DESKTOP_URL: `http://127.0.0.1:${address.port}`
    },
    stdio: "inherit"
  });
  child.on("error", finish);
  child.on("exit", (code) => {
    if (code !== null && code !== 0) finish(new Error(`Electron exited with ${code}`));
  });
  timer = setTimeout(
    () => finish(new Error("Timed out waiting for Electron renderer smoke check")),
    30000
  );
});
