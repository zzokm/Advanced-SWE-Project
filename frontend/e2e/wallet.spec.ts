import { expect, test, type Page } from "@playwright/test";
import AxeBuilder from "@axe-core/playwright";

const account = {
  customerId: "customer",
  walletId: "wallet",
  verificationLevel: "BASIC",
};
async function fixtures(page: Page, status = "COMPLETED") {
  let funded = false,
    payRequests = 0;
  const submissions: { key: string | undefined; body: string | null }[] = [];
  await page.route("**/api/v1/**", async (route) => {
    const req = route.request(),
      path = new URL(req.url()).pathname;
    if (path.endsWith("/customers")) return route.fulfill({ json: account });
    if (path.endsWith("/balance"))
      return route.fulfill({
        json: { available: funded ? "500.00" : "0.00", held: "0.00" },
      });
    if (path.endsWith("/transactions")) return route.fulfill({ json: [] });
    if (path.endsWith("/top-ups")) {
      funded = true;
      return route.fulfill({ json: { available: "500.00", held: "0.00" } });
    }
    if (path.endsWith("/billers"))
      return route.fulfill({
        json: [
          {
            id: "e",
            code: "ELECTROCO",
            name: "ElectroCo",
            active: true,
            services: [
              {
                id: "s",
                name: "Electricity bill",
                requiredInputFields: [
                  {
                    name: "meterNumber",
                    label: "Meter number",
                    required: true,
                  },
                ],
              },
            ],
          },
        ],
      });
    if (path.endsWith("/inquiry"))
      return route.fulfill({
        json: {
          billAmount: 350,
          feeAmount: 5,
          totalAmount: 355,
          remainingDailyLimit: 645,
        },
      });
    if (path.endsWith("/payments")) {
      submissions.push({
        key: req.headers()["idempotency-key"],
        body: req.postData(),
      });
      if (status === "RETRY" && payRequests++ === 0) return route.abort();
      if (status === "INSUFFICIENT")
        return route.fulfill({
          status: 422,
          json: { detail: "Insufficient funds" },
        });
    }
    if (path.includes("/payments"))
      return route.fulfill({
        json: {
          paymentId: "p1",
          reference: "PAY-TEST",
          status: status === "RETRY" ? "COMPLETED" : status,
          totalAmount: 355,
          failureReason:
            status === "FAILED" ? "The biller declined the payment." : null,
        },
      });
    return route.fulfill({ status: 404, json: {} });
  });
  return submissions;
}
async function register(page: Page) {
  await page.goto("/");
  await page.getByLabel("Full name").fill("Demo Customer");
  await page.getByLabel("Mobile number").fill("01112345678");
  await page.getByRole("button", { name: "Create wallet" }).click();
  await expect(
    page.getByRole("heading", { name: "Wallet", exact: true }),
  ).toBeVisible();
}
async function quote(page: Page) {
  await page
    .locator(".balance")
    .getByRole("button", { name: "Pay bill" })
    .click();
  await page
    .getByRole("group", { name: "Biller" })
    .getByRole("button", { name: /ElectroCo/i })
    .click();
  await page.getByLabel("Meter number").fill("123456");
  await page.getByRole("button", { name: "Check bill" }).click();
  await expect(
    page.getByRole("heading", { name: "Review payment" }),
  ).toBeVisible();
}
test("register, top up, pay, refresh status and revisit activity", async ({
  page,
}) => {
  await fixtures(page);
  await register(page);
  await page.getByRole("button", { name: "Top up", exact: true }).click();
  await page.getByLabel("Amount (EGP)").fill("500.00");
  await page.getByRole("button", { name: "Confirm top-up" }).click();
  await expect(page.getByText("500.00 EGP", { exact: true })).toBeVisible();
  await quote(page);
  await page.getByRole("button", { name: "Confirm payment" }).click();
  await expect(page.getByText("PAY-TEST", { exact: true })).toBeVisible();
  await page.getByRole("button", { name: "Refresh status" }).click();
  await expect(page.getByRole("heading", { name: "Completed" })).toBeVisible();
  await page.reload();
  await expect(page.getByRole("heading", { name: "Wallet", exact: true })).toBeVisible();
  const mobileMenu = page.getByRole("button", { name: "Open navigation" });
  if (await mobileMenu.isVisible()) await mobileMenu.click();
  await page.getByRole("button", { name: "Activity", exact: true }).click();
  await expect(
    page.getByRole("heading", { name: "Transactions", exact: true }),
  ).toBeVisible();
});

test("a held payment confirms in the background and refreshes Activity", async ({ page }) => {
  await fixtures(page, "UNKNOWN");
  let confirmed = false;
  await page.route("**/api/v1/payments/p1", route => {
    confirmed = true;
    return route.fulfill({ json: { paymentId: "p1", reference: "PAY-TEST", status: "COMPLETED", totalAmount: "355.00" } });
  });
  await page.route("**/api/v1/wallets/*/transactions*", route => route.fulfill({ json: confirmed ? [{
    id: "credit-1", type: "HOLD_CAPTURED", direction: "DEBIT", amount: "355.00",
    paymentId: "p1", reference: "PAY-TEST", reason: "Electricity payment", createdAt: "2026-12-18T10:00:00Z",
  }] : [] }));
  await register(page);
  await quote(page);
  await page.getByRole("button", { name: "Confirm payment" }).click();
  await expect(page.getByText("PAY-TEST", { exact: true })).toBeVisible();
  const mobileMenu = page.getByRole("button", { name: "Open navigation" });
  if (await mobileMenu.isVisible()) await mobileMenu.click();
  await page.getByRole("button", { name: "Activity", exact: true }).click();
  await expect(page.getByText("Payment PAY-TEST completed.")).toBeVisible({ timeout: 12000 });
  await expect(page.getByRole("button", { name: "Electricity payment" })).toBeVisible();
});
test("lost payment response keeps the same idempotency key and body after reload", async ({
  page,
}) => {
  const submissions = await fixtures(page, "RETRY");
  await register(page);
  await quote(page);
  await page.getByRole("button", { name: "Confirm payment" }).click();
  await expect(
    page.getByRole("button", { name: "Retry payment" }),
  ).toBeVisible();
  await page.reload();
  await expect(page.getByRole("heading", { name: "Wallet", exact: true })).toBeVisible();
  await page.locator(".balance").getByRole("button", { name: "Pay bill" }).click();
  await page.getByRole("button", { name: "Retry payment" }).click();
  await expect(page.getByText("PAY-TEST", { exact: true })).toBeVisible();
  expect(submissions).toHaveLength(2);
  expect(submissions[0].key).toBeTruthy();
  expect(submissions[0]).toEqual(submissions[1]);
});
for (const [status, text] of [
  ["FAILED", "The biller declined the payment."],
  ["UNKNOWN", "Funds remain held."],
  ["INSUFFICIENT", "Insufficient funds"],
]) {
  test("shows " + status + " safely", async ({ page }) => {
    await fixtures(page, status);
    await register(page);
    await quote(page);
    await page.getByRole("button", { name: "Confirm payment" }).click();
    await expect(
      page.getByRole("main").getByText(text, { exact: false }),
    ).toBeVisible();
  });
}
test("preview is isolated, theme persists, and the shell has no document scroll", async ({
  page,
}, info) => {
  const previewAccount = {
    customerId: "00000000-0000-4000-8000-000000000101",
    walletId: "00000000-0000-4000-8000-000000000201",
    verificationLevel: "VERIFIED",
    preview: true,
  };
  await page.route("**/api/v1/**", async (route) => {
    const path = new URL(route.request().url()).pathname;
    if (path.endsWith("/workspace/inbox"))
      return route.fulfill({ json: { items: [], unread: 0, hasMore: false } });
    if (path.endsWith("/preview/account"))
      return route.fulfill({ json: previewAccount });
    if (path.endsWith(`/customers/${previewAccount.customerId}`))
      return route.fulfill({
        json: {
          id: previewAccount.customerId,
          walletId: previewAccount.walletId,
          verificationLevel: previewAccount.verificationLevel,
        },
      });
    if (path.endsWith(`/wallets/${previewAccount.walletId}/balance`))
      return route.fulfill({
        json: { available: "25793.75", held: "1713.75" },
      });
    if (path.endsWith(`/wallets/${previewAccount.walletId}/transactions`))
      return route.fulfill({
        json: Array.from({ length: 10 }, (_, idx) => ({
          id: `prv-${idx}`,
          type: idx % 3 === 0 ? "TOP_UP" : "HOLD_CAPTURED",
          direction: idx % 3 === 0 ? "CREDIT" : "DEBIT",
          amount: idx % 3 === 0 ? "6500.00" : "2452.50",
          paymentId: null,
          reason:
            idx % 3 === 0
              ? "Visa Platinum top-up"
              : "ElectroCo electricity — New Cairo",
          createdAt: "2026-12-16T10:00:00+02:00",
        })),
      });
    if (path.endsWith("/billers"))
      return route.fulfill({
        json: [
          {
            id: "e",
            code: "ELECTROCO",
            name: "ElectroCo",
            active: true,
            services: [
              {
                id: "s",
                name: "Electricity bill",
                requiredInputFields: [
                  { name: "meterNumber", label: "Meter number", required: true },
                ],
              },
            ],
          },
        ],
      });
    throw new Error("Unexpected API route in preview test: " + path);
  });
  await page.goto("/");
  await page.getByRole("button", { name: "Explore a sample wallet" }).click();
  await expect(page.locator(".preview-banner")).toHaveCount(0);
  await expect(page.getByText("25,793.75 EGP")).toBeVisible();
  expect(
    await page.evaluate(() => localStorage.getItem("paylink-wallet")),
  ).toBeNull();
  await page.getByRole("button", { name: "Toggle light or dark mode" }).click();
  await expect(page.locator("html")).toHaveAttribute("data-theme", "light");
  if (info.project.name.startsWith("phone")) {
    await page.getByRole("button", { name: "Open navigation" }).click();
    await expect(page.getByRole("dialog")).toBeVisible();
    await page.keyboard.press("Escape");
  } else {
    await page.getByRole("button", { name: "Collapse sidebar" }).click();
    await expect(page.locator(".shell")).toHaveClass(/collapsed/);
    await expect(page.locator(".wordmark-full")).toBeHidden();
  }
  expect(
    await page.evaluate(
      () => document.documentElement.scrollHeight <= innerHeight,
    ),
  ).toBe(true);
  expect(
    (
      await new AxeBuilder({ page })
        .withTags(["wcag2a", "wcag2aa", "wcag21aa"])
        .analyze()
    ).violations,
  ).toEqual([]);
  await page.setViewportSize({
    width: info.project.name.startsWith("phone") ? 390 : 1440,
    height: 540,
  });
  const toolbar = await page.locator(".toolbar").boundingBox();
  await page
    .locator(".pane")
    .evaluate((element) => element.scrollTo(0, element.scrollHeight));
  expect(
    await page.locator(".pane").evaluate((element) => element.scrollTop),
  ).toBeGreaterThan(0);
  expect(await page.locator(".toolbar").boundingBox()).toEqual(toolbar);
  expect(await page.evaluate(() => window.scrollY)).toBe(0);
  await page.locator(".pane").evaluate((element) => element.scrollTo(0, 0));
  await page.setViewportSize({
    width: info.project.name.startsWith("phone") ? 390 : 1440,
    height: 900,
  });
  await page.screenshot({
    path: info.outputPath("wallet-light.png"),
    fullPage: true,
  });
  await page
    .locator(".balance")
    .getByRole("button", { name: "Pay bill" })
    .click();
  await expect(page.getByRole("group", { name: "Biller" })).toBeVisible();
  await page.getByRole("button", { name: "Go back" }).click();
  await expect(
    page.getByRole("heading", { name: "Wallet", exact: true }),
  ).toBeVisible();
  await page.screenshot({
    path: info.outputPath("payment-preview.png"),
    fullPage: true,
  });
  await page.reload();
  await expect(page.locator("html")).toHaveAttribute("data-theme", "light");
});
test("lost top-up reply reuses its reference and does not allow a second click", async ({
  page,
}) => {
  await fixtures(page);
  const submissions: (string | null)[] = [];
  await page.route("**/api/v1/wallets/*/top-ups", async (route) => {
    submissions.push(route.request().postData());
    if (submissions.length === 1) {
      await new Promise((resolve) => setTimeout(resolve, 300));
      await route.abort();
      return;
    }
    await route.fulfill({ json: { available: "25.00", held: "0.00" } });
  });
  await register(page);
  await page.getByRole("button", { name: "Top up", exact: true }).click();
  await page.getByLabel("Amount (EGP)").fill("25");
  const submit = page.getByRole("button", { name: "Confirm top-up" });
  await submit.evaluate((button) => {
    (button as HTMLButtonElement).click();
    (button as HTMLButtonElement).click();
  });
  await expect(
    page.getByRole("button", { name: "Retry top-up" }),
  ).toBeVisible();
  expect(submissions).toHaveLength(1);
  await page.reload();
  await page.getByRole("button", { name: "Top up", exact: true }).click();
  await expect(page.getByLabel("Amount (EGP)")).toBeDisabled();
  await page.getByRole("button", { name: "Retry top-up" }).click();
  await expect(
    page.getByText("Top-up complete.", { exact: true }),
  ).toBeVisible();
  expect(submissions).toHaveLength(2);
  expect(submissions[0]).toBe(submissions[1]);
});

test("shows a wallet read error and recovers on retry", async ({ page }) => {
  await fixtures(page);
  let attempts = 0;
  await page.route("**/api/v1/wallets/*/balance", async (route) => {
    if (attempts++ === 0) {
      await route.fulfill({
        status: 503,
        json: { message: "Wallet temporarily unavailable" },
      });
    } else {
      await route.fulfill({ json: { available: "100.00", held: "0.00" } });
    }
  });
  await register(page);
  await expect(
    page
      .getByRole("alert")
      .filter({ hasText: "Wallet temporarily unavailable" }),
  ).toContainText("Wallet temporarily unavailable");
  await page.getByRole("button", { name: "Retry", exact: true }).click();
  await expect(page.getByText("100.00 EGP", { exact: true })).toBeVisible();
  await expect(page.getByText("No transactions yet")).toBeVisible();
});

test("biller icon buttons show multi-service choices or direct single service, and 501 shows Not implemented toast", async ({
  page,
}) => {
  await fixtures(page);
  await page.route("**/api/v1/billers", async (route) => {
    await route.fulfill({
      json: [
        {
          id: "00000000-0000-0000-0000-000000000010",
          name: "ElectroCo",
          code: "ELECTROCO",
          active: true,
          services: [
            {
              id: "00000000-0000-0000-0000-000000000011",
              name: "Electricity bill",
              requiredInputFields: [
                { name: "meterNumber", label: "Meter number", required: true },
              ],
            },
          ],
        },
        {
          id: "00000000-0000-0000-0000-000000000020",
          name: "AquaCo",
          code: "AQUACO",
          active: true,
          services: [
            {
              id: "00000000-0000-0000-0000-000000000021",
              name: "Water bill",
              requiredInputFields: [
                { name: "accountNo", label: "Account number", required: true },
              ],
            },
            {
              id: "00000000-0000-0000-0000-000000000022",
              name: "Meter inspection",
              requiredInputFields: [
                { name: "accountNo", label: "Account number", required: true },
              ],
            },
          ],
        },
      ],
    });
  });
  await page.route("**/api/v1/payments/inquiry", async (route) => {
    await route.fulfill({
      status: 501,
      json: { message: "Inquiry not implemented for this service" },
    });
  });

  await register(page);
  await page
    .locator(".balance")
    .getByRole("button", { name: "Pay bill" })
    .click();

  // Single-service biller selects its service directly without a second service button group
  await page
    .getByRole("group", { name: "Biller" })
    .getByRole("button", { name: /ElectroCo/i })
    .click();
  await expect(page.getByRole("group", { name: "Service" })).toHaveCount(0);
  await expect(page.getByLabel("Meter number")).toBeVisible();

  // Multi-service biller displays service buttons below it
  await page
    .getByRole("group", { name: "Biller" })
    .getByRole("button", { name: /AquaCo/i })
    .click();
  await expect(page.getByRole("group", { name: "Service" })).toBeVisible();
  await page
    .getByRole("group", { name: "Service" })
    .getByRole("button", { name: /Water bill/i })
    .click();
  await page.getByLabel("Account number").fill("987654");
  await page.getByRole("button", { name: "Check bill" }).click();
  await expect(page.getByText("Not implemented.", { exact: true })).toBeVisible();
});

test("mobile top-up sends the normalized amount through inquiry and payment", async ({ page }) => {
  await fixtures(page);
  const inputs: unknown[] = [];
  await page.route("**/api/v1/billers", route => route.fulfill({ json: [{
    id: "t", code: "TOPUPNET", name: "TopUpNet", active: true,
    services: [{ id: "s", name: "Mobile top-up", requiredInputFields: [
      { name: "mobileNumber", label: "Mobile number", required: true },
      { name: "amount", label: "Top-up amount", required: false },
    ] }],
  }] }));
  await page.route("**/api/v1/payments/inquiry", async route => {
    inputs.push(route.request().postDataJSON().customerInput);
    await route.fulfill({ json: { billAmount: "25.00", feeAmount: "1.00", totalAmount: "26.00", remainingDailyLimit: "500.00" } });
  });
  await page.route("**/api/v1/payments", async route => {
    inputs.push(route.request().postDataJSON().customerInput);
    await route.fulfill({ json: { paymentId: "p", reference: "PAY-TOPUP", status: "UNKNOWN", totalAmount: "26.00" } });
  });
  await register(page);
  await page.locator(".balance").getByRole("button", { name: "Pay bill" }).click();
  await page.getByRole("group", { name: "Biller" }).getByRole("button", { name: /TopUpNet/i }).click();
  await page.getByLabel("Mobile number").fill("01012345678");
  await page.getByLabel("Top-up amount").fill("25");
  await page.getByRole("button", { name: "Check bill" }).click();
  await page.getByRole("button", { name: "Confirm payment" }).click();
  await expect(page.getByText("PAY-TOPUP", { exact: true })).toBeVisible();
  expect(inputs).toEqual([
    { mobileNumber: "01012345678", amount: "25.00" },
    { mobileNumber: "01012345678", amount: "25.00" },
  ]);
});

test("activity details and customer inbox support read state and payment navigation", async ({ page }) => {
  await fixtures(page);
  const paymentId = "00000000-0000-4000-8000-000000000123";
  const timestamp = "2026-12-18T10:00:00Z";
  let read = false;
  let refundRequested = false;
  await page.route("**/api/v1/wallets/*/transactions*", route => route.fulfill({ json: [{
    id: "transaction-1", type: "HOLD_CAPTURED", direction: "DEBIT",
    amount: "352.50", paymentId, reason: "Electricity payment", createdAt: timestamp,
  }] }));
  await page.route("**/api/v1/workspace/**", async route => {
    const path = new URL(route.request().url()).pathname;
    if (path.endsWith("/read")) {
      read = route.request().postDataJSON().read;
      return route.fulfill({ json: {} });
    }
    if (path.endsWith("/inbox")) return route.fulfill({ json: {
      unread: read ? 0 : 1, hasMore: false, items: (new URL(route.request().url()).searchParams.get("tab") === "read") === read ? [{
        id: "message-1", paymentId, eventName: "PaymentCompleted", body: "Your electricity payment is complete.",
        status: "DELIVERED", createdAt: timestamp, readAt: read ? timestamp : null,
      }] : [],
    } });
    if (path.endsWith("/refunds/" + paymentId)) {
      const refund = { id: "refund-1", paymentId, reference: "REF-TEST", amount: "352.50",
        status: "REQUESTED", reason: "Duplicate", createdAt: timestamp };
      if (route.request().method() === "POST") { refundRequested = true; return route.fulfill({ json: refund }); }
      return route.fulfill({ json: { refund: refundRequested ? refund : null } });
    }
    if (path.endsWith("/payments/" + paymentId)) return route.fulfill({ json: {
      paymentId, reference: "PAY-DETAIL", biller: "ElectroCo", billAmount: "350.00",
      feeAmount: "2.50", totalAmount: "352.50", status: "COMPLETED", accountLabel: "Meter 123456",
      createdAt: timestamp, history: [{ state: "COMPLETED", at: timestamp }],
    } });
    return route.fulfill({ status: 404, json: {} });
  });
  await register(page);
  const navigate = async (name: string) => {
    const menu = page.getByRole("button", { name: "Open navigation" });
    if (await menu.isVisible()) await menu.click();
    await page.getByRole("button", { name, exact: true }).click();
  };
  await navigate("Activity");
  await page.getByRole("button", { name: "ElectroCo — Meter 123456" }).click();
  await expect(page.getByText("PAY-DETAIL")).toBeVisible();
  await page.getByLabel("Reason for full refund").fill("Duplicate");
  await page.getByRole("button", { name: "Request refund" }).click();
  await expect(page.getByText(/REF-TEST/)).toBeVisible();
  await expect(page.getByRole("heading", { name: "Payment history" })).toBeVisible();
  await navigate("Notifications");
  await page.getByRole("button", { name: "Mark read" }).click();
  await page.getByRole("button", { name: "Read", exact: true }).click();
  await expect(page.getByRole("button", { name: "Mark unread" })).toBeVisible();
  await page.getByRole("button", { name: "Mark unread" }).click();
  await page.getByRole("button", { name: "New", exact: true }).click();
  await expect(page.getByRole("button", { name: "Mark read" })).toBeVisible();
  await page.getByRole("button", { name: "View payment" }).click();
  await expect(page.getByText("PAY-DETAIL")).toBeVisible();
});
