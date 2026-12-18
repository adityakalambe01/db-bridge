import { expect, test } from "@playwright/test";

const profile = {
  id: "00000000-0000-0000-0000-000000000001",
  name: "Browser source",
  connectorId: "sqlite",
  options: { path: "/tmp/browser.db" },
  timeoutSeconds: 10
};

test("creates, tests, and discovers a connection profile", async ({ page }) => {
  let list = [profile];

  await page.route("**/api/v1/connections**", async route => {
    const request = route.request();
    const url = new URL(request.url());

    if (request.method() === "GET") {
      await route.fulfill({ json: list });
    } else if (request.method() === "POST" && url.pathname.endsWith("/create")) {
      await route.fulfill({ status: 201, json: profile });
    } else if (request.method() === "POST" && url.pathname.endsWith("/test")) {
      await route.fulfill({ json: { profileId: profile.id, reachable: true } });
    } else if (request.method() === "POST" && url.pathname.includes("/discover")) {
      await route.fulfill({ json: {
        profileId: profile.id,
        snapshotId: "00000000-0000-0000-0000-000000000002",
        discovery: {
          provider: "sqlite",
          entities: [{ name: "browser_items", fields: [] }]
        }
      } });
    } else if (request.method() === "POST" && url.pathname === "/api/v1/connections") {
      const body = request.postDataJSON();
      list = [{ ...profile, name: body.name }];
      await route.fulfill({ status: 201, json: list[0] });
    } else if (request.method() === "POST" && url.pathname.endsWith("/selection/test")) {
      await route.fulfill({ json: {
        source: { profileId: profile.id, reachable: true },
        target: { profileId: profile.id, reachable: true }
      } });
    } else {
      await route.fulfill({ json: list });
    }
  });

  await page.goto("/connections");
  await page.getByLabel("Password").fill("admin-password");
  await page.getByLabel("Profile name").fill("Browser source");
  await page.getByLabel("Provider").selectOption("sqlite");
  await page.getByLabel("Connection URI").fill("sqlite:/tmp/browser.db");
  await page.getByRole("button", { name: "Create profile" }).click();

  await expect(page.getByRole("status")).toContainText("Connection profile created");
  await expect(page.getByText("Browser source (sqlite)")).toBeVisible();

  await page.getByRole("button", { name: "Test", exact: true }).click();
  await expect(page.getByRole("status")).toContainText("Connection test succeeded");

  await page.getByRole("button", { name: "Browse schema" }).click();
  await expect(page.getByText(/browser_items/)).toBeVisible();
  await expect(page.getByLabel("Connection URI")).not.toHaveValue(/admin-password/);
});
