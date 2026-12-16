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
    .getByLabel("Biller", { exact: true })
    .selectOption({ label: "ElectroCo" });
  await page
    .getByLabel("Service", { exact: true })
    .selectOption({ label: "Electricity bill" });
  await page.locator('input[id^="bill-"]').fill("CI-METER-123456");
  await page.getByRole("button", { name: "Check bill" }).click();
  await page.getByRole("button", { name: "Confirm payment" }).click();
  await expect(page.getByRole("heading", { name: "Completed" })).toBeVisible({
    timeout: 20000,
  });
  await expect(page.getByRole("main").getByText(/PAY-/)).toBeVisible();
});
