import { expect, test } from "@playwright/test";
test("real Compose journey through ElectroCo on desktop and phone", async ({
  page,
}) => {
  test.setTimeout(60000);
  await page.goto("/");
  await page.getByLabel("Full name").fill("Compose wallet demo");
  await page
    .getByLabel("Mobile number")
    .fill(
      "011" + String(Math.floor(Math.random() * 100_000_000)).padStart(8, "0"),
    );
  await page.getByRole("button", { name: "Create wallet" }).click();
  await page.getByRole("button", { name: "Top up", exact: true }).click();
  await page.getByLabel("Amount (EGP)").fill("500.00");
  await page.getByRole("button", { name: "Confirm top-up" }).click();
  await expect(page.getByText("500.00 EGP", { exact: true })).toBeVisible();
  await page
    .locator(".balance")
    .getByRole("button", { name: "Pay bill" })
    .click();
  await page
    .getByRole("group", { name: "Biller" })
    .getByRole("button", { name: /ElectroCo/i })
    .click();
  await page.locator('input[id^="bill-"]').fill("CI-METER-123456");
  await page.getByRole("button", { name: "Check bill" }).click();
  await page.getByRole("button", { name: "Confirm payment" }).click();
  await expect(page.getByRole("heading", { name: "Completed" })).toBeVisible({
    timeout: 20000,
  });
  await expect(page.getByRole("main").getByText(/PAY-/)).toBeVisible();
  const navigate = async (name: string) => {
    const menu = page.getByRole("button", { name: "Open navigation" });
    if (await menu.isVisible()) await menu.click();
    await page.getByRole("button", { name, exact: true }).click();
  };
  await navigate("Activity");
  const topUp = page.getByRole("button", { name: "Wallet top-up" });
  await expect(topUp).toBeVisible();
  await topUp.click();
  await expect(page.getByRole("heading", { name: "Top-up details" })).toBeVisible();
  const reference = await page.locator(".detail-grid dd").first().textContent();
  expect(reference).toBeTruthy();
  await navigate("Notifications");
  await expect(page.getByText("Wallet top-up " + reference + " received: 500.00 EGP.")).toBeVisible();
  await expect(page.getByRole("button", { name: "View payment" }).first()).toBeVisible({ timeout: 20000 });
  await page.getByRole("button", { name: "View payment" }).first().click();
  await expect(page.getByRole("heading", { name: "Payment history" })).toBeVisible();

});

test("real TopUpNet mobile payment receives its signed callback", async ({ page }) => {
  test.setTimeout(90000);
  await page.goto("/");
  await page.getByLabel("Full name").fill("TopUpNet CI customer");
  await page.getByLabel("Mobile number").fill(
    "011" + String(Math.floor(Math.random() * 100_000_000)).padStart(8, "0"),
  );
  await page.getByRole("button", { name: "Create wallet" }).click();
  await page.getByRole("button", { name: "Top up", exact: true }).click();
  await page.getByLabel("Amount (EGP)").fill("500.00");
  await page.getByRole("button", { name: "Confirm top-up" }).click();
  await expect(page.getByText("500.00 EGP", { exact: true })).toBeVisible();
  await page.locator(".balance").getByRole("button", { name: "Pay bill" }).click();
  await page.getByRole("group", { name: "Biller" })
    .getByRole("button", { name: /TopUpNet/i }).click();
  await page.getByLabel("Mobile number").fill("01012345678");
  await page.getByLabel("Top-up amount").fill("25");
  await page.getByRole("button", { name: "Check bill" }).click();
  await page.getByRole("button", { name: "Confirm payment" }).click();
  await expect(page.getByRole("heading", { name: "Awaiting biller confirmation" }))
    .toBeVisible({ timeout: 20000 });
  await expect(async () => {
    await page.getByRole("button", { name: "Refresh status" }).click();
    await expect(page.getByRole("heading", { name: "Completed" })).toBeVisible({ timeout: 3000 });
  }).toPass({ timeout: 60000 });
});
