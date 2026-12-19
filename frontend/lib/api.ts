export type Customer = {
  customerId: string;
  walletId: string;
  verificationLevel: string;
};
export type Balance = { available: string; held: string };
export type Transaction = {
  id: string;
  type: string;
  direction: string;
  amount: string;
  paymentId: string | null;
  reason: string | null;
  reference: string;
  createdAt: string;
};
export type Field = { name: string; label: string; required: boolean };
export type Service = {
  id: string;
  name: string;
  requiredInputFields: Field[];
};
export type Biller = {
  id: string;
  name: string;
  code: string;
  active: boolean;
  services: Service[];
};
export type Inquiry = {
  billAmount: string;
  feeAmount: string;
  totalAmount: string;
  remainingDailyLimit: string;
};
export type Payment = {
  paymentId: string;
  reference: string;
  status: string;
  totalAmount: string;
  message?: string;
  failureReason?: string;
};
const amounts = new Set([
  "available",
  "held",
  "amount",
  "billAmount",
  "feeAmount",
  "totalAmount",
  "remainingDailyLimit",
]);
export function decode<T>(raw: string): T {
  return JSON.parse(raw, (key, value, context?: { source?: string }) =>
    amounts.has(key) && typeof value === "number"
      ? (context?.source ?? String(value))
      : value,
  );
}
export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
  ) {
    super(message);
  }
}
export async function api<T>(
  path: string,
  payload?: object,
  key?: string,
  previewSession = false,
): Promise<T> {
  const response = await fetch(
    "/api/v1" + path,
    payload === undefined
      ? { cache: "no-store", headers: previewSession ? { "X-PayLink-Preview": "true" } : undefined }
      : {
          method: "POST",
          body: JSON.stringify(payload),
          headers: {
            "Content-Type": "application/json",
            ...(previewSession ? { "X-PayLink-Preview": "true" } : {}),
            ...(key ? { "Idempotency-Key": key } : {}),
          },
        },
  );
  const text = await response.text();
  if (!response.ok) {
    let message = "PayLink could not complete this request.";
    try {
      const detail = JSON.parse(text);
      message = [detail.detail, detail.message, detail.reason, detail.error]
        .find((value) => typeof value === "string" && value.trim()) ?? message;
    } catch {}
    throw new ApiError(response.status, message);
  }
  return decode<T>(text);
}
export function decimal(value: string): string | null {
  const clean = value.trim();
  if (!/^\d{1,12}(\.\d{1,2})?$/.test(clean)) return null;
  const [whole, cents = ""] = clean.split(".");
  if (BigInt(whole) === 0n && !/[1-9]/.test(cents)) return null;
  return BigInt(whole).toString() + "." + cents.padEnd(2, "0");
}
export function money(value: string) {
  const [whole, fraction = ""] = String(value).split(".");
  return (
    whole.replace(/\B(?=(\d{3})+(?!\d))/g, ",") +
    "." +
    fraction.padEnd(2, "0") +
    " EGP"
  );
}
export type Attempt<T> = { key: string; payload: T };
export function beginAttempt<T>(
  saved: Attempt<T> | null,
  payload: T,
  newKey = () => crypto.randomUUID(),
) {
  return saved ?? { key: newKey(), payload };
}
export const uncertain = (error: unknown) =>
  !(error instanceof ApiError) ||
  error.status >= 500 ||
  error.status === 408 ||
  error.status === 429;
export const statusLabel = (status: string) =>
  status === "UNKNOWN"
    ? "Pending confirmation"
    : status.charAt(0) + status.slice(1).toLowerCase().replaceAll("_", " ");
