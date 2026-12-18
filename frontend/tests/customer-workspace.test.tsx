import { afterEach, expect, it, vi } from "vitest";
import { cleanup, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { CustomerInbox, PaymentDetails, RefundSupportPreview } from "../components/customer-workspace";

const detail = {
  paymentId: "payment-1", reference: "PAY-1", biller: "ElectroCo",
  billAmount: "350.00", feeAmount: "2.50", totalAmount: "352.50",
  status: "COMPLETED", createdAt: "2026-12-18T10:00:00Z",
  history: [{ state: "COMPLETED", at: "2026-12-18T10:00:00Z" }],
};
const response = (value: unknown, status = 200) => new Response(JSON.stringify(value), { status });
afterEach(() => { cleanup(); vi.restoreAllMocks(); sessionStorage.clear(); });

it("keeps live refunds disabled and shows the payment breakdown", async () => {
  vi.spyOn(globalThis, "fetch").mockImplementation(async () => response(detail));
  render(<PaymentDetails id="payment-1" preview={false} />);
  expect(await screen.findByText("PAY-1")).toBeTruthy();
  expect(screen.getByText("ElectroCo")).toBeTruthy();
  expect((screen.getByRole("button", { name: "Request refund" }) as HTMLButtonElement).disabled).toBe(true);
});

it("prevents duplicate preview refunds and supports a synthetic decision", async () => {
  vi.spyOn(globalThis, "fetch").mockImplementation(async () => response(detail));
  const user = userEvent.setup();
  const view = render(<PaymentDetails id="payment-1" preview />);
  await user.click(await screen.findByRole("button", { name: "Request preview refund" }));
  expect((screen.getByRole("button", { name: "Request recorded" }) as HTMLButtonElement).disabled).toBe(true);
  view.unmount();
  const support = render(<RefundSupportPreview />);
  await user.click(await screen.findByRole("button", { name: "Preview approve" }));
  expect(await screen.findByText(/APPROVED/)).toBeTruthy();
  support.unmount();
  render(<PaymentDetails id="payment-1" preview />);
  expect(await screen.findByText("Preview status: APPROVED")).toBeTruthy();
});

it("recovers inbox errors and updates read state using the preview session", async () => {
  let read = false, fail = true;
  const fetcher = vi.spyOn(globalThis, "fetch").mockImplementation(async (_url, init) => {
    if (fail) { fail = false; return response({ message: "Unavailable" }, 503); }
    if (init?.method === "POST") { read = true; return response({}); }
    return response({ unread: read ? 0 : 1, hasMore: false, items: [{
      id: "message-1", paymentId: "payment-1", body: "Payment completed.",
      createdAt: "2026-12-18T10:00:00Z", readAt: read ? "2026-12-18T10:00:00Z" : null,
    }] });
  });
  const user = userEvent.setup();
  const onUnread = vi.fn();
  render(<CustomerInbox preview onPayment={vi.fn()} onUnread={onUnread} />);
  await user.click(await screen.findByRole("button", { name: "Retry" }));
  await user.click(await screen.findByRole("button", { name: "Mark read" }));
  expect(await screen.findByRole("button", { name: "Mark unread" })).toBeTruthy();
  await waitFor(() => expect(onUnread).toHaveBeenCalledWith(0));
  expect(fetcher.mock.calls.some(([, init]) => new Headers(init?.headers).get("X-PayLink-Preview") === "true")).toBe(true);
});
