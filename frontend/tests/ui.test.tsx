import { afterEach, expect, it, vi } from "vitest";
import { cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { ThemeProvider } from "next-themes";
import { Button, Input, Label } from "../components/ui";
import { WalletApp } from "../components/wallet";
afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});
it("allows a keyboard user to enter and submit a labeled amount", async () => {
  let submitted = "";
  render(
    <form
      onSubmit={(event) => {
        event.preventDefault();
        submitted = String(new FormData(event.currentTarget).get("amount"));
      }}
    >
      <Label htmlFor="amount">Amount</Label>
      <Input id="amount" name="amount" required />
      <Button variant="primary">Top up</Button>
    </form>,
  );
  const user = userEvent.setup();
  await user.tab();
  expect(document.activeElement).toBe(screen.getByLabelText("Amount"));
  await user.keyboard("25.50");
  await user.tab();
  await user.keyboard("{Enter}");
  expect(submitted).toBe("25.50");
});

it("supports persistent preview mode isolated from main wallet, back button, and clickable breadcrumbs", async () => {
  vi.spyOn(globalThis, "fetch").mockImplementation(async (input) => {
    const url = String(input);
    if (url.endsWith("/preview/account")) {
      return new Response(
        JSON.stringify({
          customerId: "00000000-0000-4000-8000-000000000101",
          walletId: "00000000-0000-4000-8000-000000000201",
          verificationLevel: "VERIFIED",
          preview: true,
        }),
        { status: 200 },
      );
    }
    if (url.includes("/balance")) {
      return new Response(
        JSON.stringify({ available: "25793.75", held: "1713.75" }),
        { status: 200 },
      );
    }
    if (url.includes("/transactions")) {
      const pageNum = url.includes("page=1") ? 1 : 0;
      const count = pageNum === 0 ? 10 : 4;
      const items = Array.from({ length: count }, (_, idx) => ({
        id: `tx-${pageNum}-${idx}`,
        type: "TOP_UP",
        direction: "CREDIT",
        amount: "6500.00",
        paymentId: null,
        reason: `Wallet top-up (TOPUP-${pageNum * 10 + idx + 1})`,
        reference: `TOPUP-${pageNum * 10 + idx + 1}`,
        createdAt: "2026-12-16T10:00:00+02:00",
      }));
      return new Response(JSON.stringify(items), { status: 200 });
    }
    return new Response(JSON.stringify([]), { status: 200 });
  });

  const user = userEvent.setup();
  render(
    <ThemeProvider attribute="data-theme" defaultTheme="dark">
      <WalletApp />
    </ThemeProvider>,
  );

  const exploreBtn = await screen.findByRole("button", {
    name: "Explore a sample wallet",
  });
  expect(exploreBtn.classList.contains("subtle-action-button")).toBe(true);
  await user.click(exploreBtn);
  expect((await screen.findByRole("button", { name: "View all" })).classList.contains("subtle-action-button")).toBe(true);

  expect(document.querySelector(".preview-banner")).toBeNull();
  expect(await screen.findByText("25,793.75 EGP")).toBeTruthy();
  expect(sessionStorage.getItem("paylink-wallet")).toBeNull();

  await user.click(screen.getByRole("button", { name: /^Activity$/ }));
  expect(
    screen.getByRole("heading", { name: "Transactions" }),
  ).toBeTruthy();
  expect(await screen.findByText("Page 1")).toBeTruthy();
  expect(screen.queryByText(/Wallet top-up \(TOPUP-1\)/)).toBeNull();
  await user.click(screen.getAllByRole("button", { name: "Wallet top-up" })[0]);
  expect(await screen.findByRole("heading", { name: "Top-up details" })).toBeTruthy();
  expect(screen.getByText("TOPUP-1")).toBeTruthy();
  await user.click(screen.getByRole("button", { name: "Go back" }));
  expect(await screen.findByText("Page 1")).toBeTruthy();

  await user.click(screen.getByRole("button", { name: "Next" }));
  expect((await screen.findAllByText("Page 2")).length).toBeGreaterThanOrEqual(
    1,
  );

  await user.click(screen.getByRole("button", { name: "Go back" }));
  expect(await screen.findByText("Page 1")).toBeTruthy();

  const breadcrumbPayLink = screen
    .getByRole("navigation", { name: "Breadcrumb" })
    .querySelector("button");
  expect(breadcrumbPayLink).toBeTruthy();
  await user.click(breadcrumbPayLink!);
  expect(
    screen.getByRole("heading", { name: /^Wallet$/ }),
  ).toBeTruthy();
});
