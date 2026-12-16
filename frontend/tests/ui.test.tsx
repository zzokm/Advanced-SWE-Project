import { afterEach, expect, it } from "vitest";
import { cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { ThemeProvider } from "next-themes";
import { Button, Input, Label } from "../components/ui";
import { WalletApp } from "../components/wallet";
afterEach(cleanup);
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

it("supports preview mode without top banner, rich sample data, back button, and clickable breadcrumbs", async () => {
  const user = userEvent.setup();
  render(
    <ThemeProvider attribute="data-theme" defaultTheme="dark">
      <WalletApp />
    </ThemeProvider>,
  );

  const exploreBtn = await screen.findByRole("button", {
    name: "Explore a sample wallet",
  });
  await user.click(exploreBtn);

  expect(document.querySelector(".preview-banner")).toBeNull();
  expect(screen.getByText("4,820.50 EGP")).toBeTruthy();

  await user.click(screen.getByRole("button", { name: /^Activity$/ }));
  expect(
    screen.getByRole("heading", { name: "Transactions" }),
  ).toBeTruthy();
  expect(screen.getByText("Page 1 of 2")).toBeTruthy();

  await user.click(screen.getByRole("button", { name: "Next" }));
  expect(screen.getByText("Page 2 of 2")).toBeTruthy();

  await user.click(screen.getByRole("button", { name: "Go back" }));
  expect(screen.getByText("Page 1 of 2")).toBeTruthy();

  const breadcrumbPayLink = screen
    .getByRole("navigation", { name: "Breadcrumb" })
    .querySelector("button");
  expect(breadcrumbPayLink).toBeTruthy();
  await user.click(breadcrumbPayLink!);
  expect(
    screen.getByRole("heading", { name: /^Wallet$/ }),
  ).toBeTruthy();
});
