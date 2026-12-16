import { defineConfig, devices } from "@playwright/test";
const live = Boolean(process.env.PAYLINK_E2E_URL);
const localChrome = process.env.PAYLINK_CHROME_EXECUTABLE;
export default defineConfig({
  testDir: "./e2e",
  testMatch: live ? "live.spec.ts" : "wallet.spec.ts",
  fullyParallel: true,
  timeout: 45000,
  retries: process.env.CI ? 1 : 0,
  reporter: [["list"], ["html", { open: "never" }]],
  use: {
    baseURL: process.env.PAYLINK_E2E_URL ?? "http://127.0.0.1:3100",
    trace: "retain-on-failure",
    screenshot: "only-on-failure",
  },
  webServer: live
    ? undefined
    : {
        command: "npm run start -- --hostname 127.0.0.1 --port 3100",
        url: "http://127.0.0.1:3100",
        reuseExistingServer: !process.env.CI,
        timeout: 120000,
      },
  projects: [
    {
      name: "desktop-chromium",
      use: {
        ...devices["Desktop Chrome"],
        launchOptions: localChrome
          ? { executablePath: localChrome }
          : undefined,
      },
    },
    {
      name: "phone-chromium",
      use: {
        ...devices["Pixel 7"],
        launchOptions: localChrome
          ? { executablePath: localChrome }
          : undefined,
      },
    },
    ...(live || localChrome
      ? []
      : [
          { name: "desktop-firefox", use: devices["Desktop Firefox"] },
          { name: "desktop-webkit", use: devices["Desktop Safari"] },
          { name: "phone-webkit", use: devices["iPhone 13"] },
        ]),
  ],
});
