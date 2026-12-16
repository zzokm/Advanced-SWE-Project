import { describe, expect, it } from "vitest";
import {
  ApiError,
  beginAttempt,
  decimal,
  decode,
  money,
  statusLabel,
  uncertain,
} from "../lib/api";
import { allowedRoute } from "../lib/routes";
describe("money and request recovery", () => {
  it("normalizes valid cent amounts and rejects invalid inputs", () => {
    expect(decimal("0009.2")).toBe("9.20");
    for (const value of ["0", "0.00", "1.002", "1e3", "-1", "1,000", ""])
      expect(decimal(value)).toBeNull();
    expect(money("1248.50")).toBe("1,248.50 EGP");
  });
  it("preserves monetary decimals from the backend and leaves counts numeric", () => {
    expect(
      decode('{"available":123.45,"feeAmount":4.5,"held":"10.00","count":2}'),
    ).toEqual({
      available: "123.45",
      feeAmount: "4.5",
      held: "10.00",
      count: 2,
    });
  });
  it("retries the original payload and key, and recognizes uncertain errors", () => {
    const first = beginAttempt(null, { amount: "12.50" }, () => "original");
    expect(beginAttempt(first, { amount: "88.00" }, () => "new")).toBe(first);
    expect(uncertain(new ApiError(503, "Unavailable"))).toBe(true);
    expect(uncertain(new ApiError(422, "Declined"))).toBe(false);
    expect(statusLabel("UNKNOWN")).toBe("Pending confirmation");
  });
});
it("limits the browser gateway to customer endpoints", () => {
  const id = "bdbb16c0-0712-467b-832d-84a18bfe8dd0";
  expect(allowedRoute("POST", ["wallets", id, "top-ups"])).toBe(true);
  expect(allowedRoute("GET", ["payments", id])).toBe(true);
  expect(allowedRoute("GET", ["support", "payments", id])).toBe(false);
  expect(allowedRoute("GET", ["wallets", "..", "balance"])).toBe(false);
  expect(allowedRoute("POST", ["billers"])).toBe(false);
});
