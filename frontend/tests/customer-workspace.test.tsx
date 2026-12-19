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
afterEach(() => { cleanup(); vi.restoreAllMocks(); sessionStorage.clear(); localStorage.clear(); });

it("requests a live refund and displays the persisted reference", async () => {
  let requested = false;
  vi.spyOn(globalThis, "fetch").mockImplementation(async (url, init) => {
    if (String(url).includes("/workspace/refunds/")) {
      const refund = { id: "refund-1", paymentId: "payment-1", reference: "REF-1",
        amount: "352.50", status: "REQUESTED", reason: "Duplicate", createdAt: detail.createdAt };
      if (init?.method === "POST") { requested = true; return response(refund); }
      return response({ refund: requested ? refund : null });
    }
    return response(detail);
  });
  const user = userEvent.setup();
  render(<PaymentDetails id="payment-1" preview={false} />);
  expect(await screen.findByText("PAY-1")).toBeTruthy();
  await user.type(await screen.findByLabelText("Reason for full refund"), "Duplicate");
  await user.click(screen.getByRole("button", { name: "Request refund" }));
  expect(await screen.findByText("REQUESTED")).toBeTruthy();
  expect(screen.getByText(/REF-1/)).toBeTruthy();
  expect(screen.queryByRole("button", { name: "Request refund" })).toBeNull();
});

it("opens the live support queue and records an approval", async () => {
  let approved = false;
  vi.spyOn(globalThis, "fetch").mockImplementation(async (url) => {
    if (String(url).includes("/approve")) { approved = true; return response({ status: "APPROVED" }); }
    return response({ items: approved ? [] : [{ id: "refund-1", paymentId: "payment-1",
      reference: "REF-1", amount: "352.50", reason: "Duplicate", status: "REQUESTED" }], hasMore: false });
  });
  const user = userEvent.setup();
  render(<RefundSupportPreview preview={false} />);
  await user.type(await screen.findByLabelText("Support actor ID"), "agent");
  await user.type(screen.getByLabelText("Support token"), "test-token");
  await user.click(screen.getByRole("button", { name: "Open support queue" }));
  expect(await screen.findByText("REF-1")).toBeTruthy();
  await user.type(screen.getByLabelText("Decision reason"), "Verified");
  await user.click(screen.getByRole("button", { name: "Approve" }));
  await waitFor(() => expect(approved).toBe(true));
});

it("uses persisted preview refund requests and support decisions", async () => {
  let refund: { id: string; paymentId: string; reference: string; paymentReference: string; amount: string; status: string; reason: string; createdAt: string } | null = null;
  vi.spyOn(globalThis, "fetch").mockImplementation(async (url, init) => {
    const path = String(url);
    if (path.includes("/workspace/preview-refunds/")) {
      if (refund) Object.assign(refund, { status: "APPROVED", decidedAt: detail.createdAt, decisionReason: "Verified" });
      return response(refund);
    }
    if (path.includes("/workspace/preview-refunds")) return response({ items: refund ? [refund] : [], hasMore: false });
    if (path.includes("/workspace/refunds/")) {
      if (init?.method === "POST") {
        refund = { id: "refund-1", paymentId: "payment-1", reference: "REF-1", paymentReference: "PAY-1", amount: "352.50", status: "REQUESTED", reason: "Duplicate", createdAt: detail.createdAt };
        return response(refund);
      }
      return response({ refund });
    }
    return response(detail);
  });
  const user = userEvent.setup();
  const view = render(<PaymentDetails id="payment-1" preview />);
  await user.type(await screen.findByLabelText("Reason for full refund"), "Duplicate");
  await user.click(screen.getByRole("button", { name: "Request refund" }));
  expect(await screen.findByText("REQUESTED")).toBeTruthy();
  view.unmount();
  const support = render(<RefundSupportPreview />);
  await user.type(await screen.findByLabelText("Decision reason"), "Verified");
  await user.click(await screen.findByRole("button", { name: "Approve" }));
  await waitFor(() => expect(refund?.status).toBe("APPROVED"));
  support.unmount();
  render(<PaymentDetails id="payment-1" preview />);
  expect(await screen.findByText("APPROVED")).toBeTruthy();
  expect(await screen.findByText("Refund requested")).toBeTruthy();
  expect(await screen.findByText("Refunded")).toBeTruthy();
  expect(await screen.findByText(/Refund credited to your wallet as a separate transaction\./)).toBeTruthy();
  expect(screen.getByText("Refund request reference")).toBeTruthy();
  expect(screen.getByText("Original payment reference")).toBeTruthy();
  expect(screen.getByText("Request reason")).toBeTruthy();
  expect(screen.getByText("Approval reason")).toBeTruthy();
  expect(screen.getByText("Refund transaction reference")).toBeTruthy();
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

it("silently signs out when saved support credentials are rejected", async () => {
  localStorage.setItem("paylink-support-access", JSON.stringify({ actor: "agent", token: "expired" }));
  const fetcher = vi.spyOn(globalThis, "fetch").mockResolvedValue(response({}, 403));
  render(<RefundSupportPreview preview={false} />);
  expect(await screen.findByLabelText("Support token")).toBeTruthy();
  expect(fetcher).toHaveBeenCalledTimes(1);
  expect(localStorage.getItem("paylink-support-access")).toBeNull();
  expect(screen.queryByRole("alert")).toBeNull();
});
