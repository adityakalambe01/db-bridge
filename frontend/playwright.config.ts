import { defineConfig } from "@playwright/test";

export default defineConfig({
  testDir: "./test/e2e",
  timeout: 30_000,
  use: { baseURL: "http://127.0.0.1:3100" },
  webServer: {
    command: "npm run build && npm start -- -p 3100",
    url: "http://127.0.0.1:3100/connections",
    reuseExistingServer: false,
    timeout: 120_000
  }
});
