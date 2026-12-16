import { afterEach, expect, it } from "vitest";
import { cleanup, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Button, Input, Label } from "../components/ui";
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
