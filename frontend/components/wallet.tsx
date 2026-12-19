"use client";

import { useEffect, useState, useRef, type FormEvent } from "react";
import { useTheme } from "next-themes";
import { toast } from "sonner";
import {
  AlertCircle,
  AlertTriangle,
  ArrowDownLeft,
  ArrowLeft,
  ArrowUpRight,
  Ban,
  Banknote,
  Bell,
  Building2,
  CheckCircle2,
  ChevronRight,
  Clock,
  Droplets,
  Flame,
  History,
  Loader2,
  Menu,
  Moon,
  PanelLeftClose,
  PanelLeftOpen,
  Plus,
  Receipt,
  RefreshCw,
  RotateCcw,
  ShieldCheck,
  Smartphone,
  Sun,
  Wallet,
  Wifi,
  XCircle,
  Zap,
} from "lucide-react";
import {
  ApiError,
  api,
  beginAttempt,
  decimal,
  money,
  statusLabel,
  uncertain,
  type Attempt,
  type Balance,
  type Biller,
  type Customer,
  type Inquiry,
  type Payment,
  type Transaction,
} from "../lib/api";
import { Button, Input, Label, Overlay } from "./ui";
import { LiveRefundDetails, VerificationSupport } from "./live-refunds";
import { CustomerInbox, PaymentDetails, RefundSupportPreview, previewUnread } from "./customer-workspace";

type Page = "Wallet" | "Pay bill" | "Activity" | "Verification" | "Notifications" | "Payment details" | "Top-up details" | "Refunds" | "Verification requests";
type ActivityFilter = "ALL" | "PAYMENT" | "TOP_UP" | "REFUND";
type TopUp = {
  amount: string;
  method: "CARD";
  reference: string;
  cardToken: string;
};
type Pay = {
  customerId: string;
  walletId: string;
  billerId: string;
  serviceId: string;
  billAmount: string;
  customerInput: Record<string, string>;
};

const nav = [
  { page: "Wallet", icon: Wallet },
  { page: "Pay bill", icon: Receipt },
  { page: "Activity", icon: History },
  { page: "Verification", icon: ShieldCheck },
  { page: "Notifications", icon: Bell },
] as const;

const REASON_EXPLANATIONS: Record<string, string> = {
  INSUFFICIENT_FUNDS:
    "Your available wallet balance is lower than the payment total. Top up your wallet and try again.",
  DAILY_LIMIT_EXCEEDED:
    "This payment exceeds your remaining daily wallet limit. Upgrade your verification tier or try tomorrow.",
  VELOCITY_LIMIT_EXCEEDED:
    "Too many payment attempts in a short window. Please wait a few minutes before retrying.",
  ACCOUNT_BLOCKED:
    "Your account is temporarily locked for security reasons. Please wait for the cooldown to expire.",
  BILLER_UNAVAILABLE:
    "The biller service is temporarily unreachable. No funds were captured.",
};

const read = <T,>(key: string): T | null => {
  try {
    return JSON.parse(localStorage.getItem(key) ?? "null") as T | null;
  } catch {
    return null;
  }
};

const messageOf = (error: unknown) =>
  error instanceof Error ? error.message : "Please try again.";

function isNotImplementedError(error: unknown): boolean {
  if (error instanceof ApiError) {
    if (error.status === 501 || error.status === 404) return true;
    const msg = error.message.toLowerCase();
    if (
      msg.includes("not implemented") ||
      msg.includes("unsupported") ||
      msg.includes("route unavailable")
    ) {
      return true;
    }
  }
  return false;
}

function showFailureToast(error: unknown, id?: string | number) {
  const options = id !== undefined ? { id } : undefined;
  if (isNotImplementedError(error)) {
    toast.info("Not implemented.", options);
    return;
  }
  toast.error(messageOf(error), options);
}

function BillerIcon({ biller }: { biller: Pick<Biller, "code" | "name"> }) {
  const key = `${biller.code} ${biller.name}`.toLowerCase();
  if (key.includes("electro") || key.includes("electric") || key.includes("power")) {
    return <Zap size={18} />;
  }
  if (key.includes("aqua") || key.includes("water")) {
    return <Droplets size={18} />;
  }
  if (key.includes("topup") || key.includes("mobile") || key.includes("telecom")) {
    return <Smartphone size={18} />;
  }
  if (key.includes("gas") || key.includes("petro")) {
    return <Flame size={18} />;
  }
  if (key.includes("net") || key.includes("internet") || key.includes("dsl")) {
    return <Wifi size={18} />;
  }
  return <Building2 size={18} />;
}

function ServiceIcon({ name }: { name: string }) {
  const key = name.toLowerCase();
  if (key.includes("electric") || key.includes("power") || key.includes("meter")) {
    return <Zap size={17} />;
  }
  if (key.includes("water")) {
    return <Droplets size={17} />;
  }
  if (key.includes("mobile") || key.includes("top-up") || key.includes("topup")) {
    return <Smartphone size={17} />;
  }
  if (key.includes("gas")) {
    return <Flame size={17} />;
  }
  if (key.includes("internet") || key.includes("wifi") || key.includes("fiber")) {
    return <Wifi size={17} />;
  }
  return <Receipt size={17} />;
}

const date = new Intl.DateTimeFormat("en-GB", {
  dateStyle: "medium",
  timeStyle: "short",
  timeZone: "Africa/Cairo",
});

function describeFailure(raw?: string | null) {
  if (!raw) return null;
  const normalized = raw.trim().toUpperCase();
  if (REASON_EXPLANATIONS[normalized]) {
    return { code: normalized, summary: REASON_EXPLANATIONS[normalized] };
  }
  return { code: null, summary: raw };
}

function statusTone(status: string) {
  switch (status) {
    case "COMPLETED":
      return "success";
    case "UNKNOWN":
      return "warning";
    case "FAILED":
    case "REJECTED":
      return "danger";
    case "REFUNDED":
    case "INITIATED":
    case "FUNDS_HELD":
    case "SENT_TO_BILLER":
      return "info";
    default:
      return "neutral";
  }
}

function StatusIcon({ status }: { status: string }) {
  switch (status) {
    case "COMPLETED":
      return <CheckCircle2 size={20} />;
    case "UNKNOWN":
      return <Clock size={20} />;
    case "REJECTED":
      return <Ban size={20} />;
    case "FAILED":
      return <XCircle size={20} />;
    case "REFUNDED":
      return <RotateCcw size={20} />;
    default:
      return <Loader2 size={20} className="spin" />;
  }
}

type PaymentSummary = {
  paymentId: string;
  reference: string;
  biller: string;
  status: string;
  accountLabel?: string | null;
};

const ledgerPriority = (type: string) =>
  type === "HOLD_CAPTURED"
    ? 3
    : type === "HOLD_RELEASED"
      ? 2
      : type === "HOLD_CREATED"
        ? 1
        : 0;

function groupActivityRows(rows: Transaction[]): Transaction[] {
  const result: Transaction[] = [];
  const paymentIndex = new Map<string, number>();
  for (const row of rows) {
    if (!row.paymentId || row.type === "REFUND") {
      result.push(row);
      continue;
    }
    const existingIdx = paymentIndex.get(row.paymentId);
    if (existingIdx === undefined) {
      paymentIndex.set(row.paymentId, result.length);
      result.push(row);
      continue;
    }
    const existing = result[existingIdx];
    const replace = ledgerPriority(row.type) > ledgerPriority(existing.type);
    const latestAt =
      new Date(row.createdAt).getTime() > new Date(existing.createdAt).getTime()
        ? row.createdAt
        : existing.createdAt;
    result[existingIdx] = replace
      ? { ...row, createdAt: latestAt }
      : { ...existing, createdAt: latestAt };
  }
  return result;
}

const STATE_LIKE_REASONS = new Set([
  "payment charged",
  "funds held for payment",
  "funds released",
  "hold created",
  "hold captured",
  "hold released",
]);

function activityTitle(row: Transaction, detail?: PaymentSummary): string {
  if (row.type === "TOP_UP") return "Wallet top-up";
  if (row.type === "REFUND") {
    if (detail?.biller) {
      return detail.accountLabel
        ? `Refund · ${detail.biller} — ${detail.accountLabel}`
        : `Refund · ${detail.biller}`;
    }
    return "Refund";
  }
  if (row.paymentId && detail?.biller) {
    return detail.accountLabel
      ? `${detail.biller} — ${detail.accountLabel}`
      : `${detail.biller} payment`;
  }
  if (row.paymentId) {
    const clean = row.reason?.trim();
    if (clean && !STATE_LIKE_REASONS.has(clean.toLowerCase())) return clean;
    return "Bill payment";
  }
  return row.reason || row.type.toLowerCase().replaceAll("_", " ");
}

function activityStatusLabel(row: Transaction, detail?: PaymentSummary): string {
  if (row.type === "TOP_UP") return "Completed";
  if (row.type === "REFUND") return "Refunded";
  if (detail?.status) {
    if (["FUNDS_HELD", "SENT_TO_BILLER", "INITIATED"].includes(detail.status)) {
      return "Pending";
    }
    return statusLabel(detail.status);
  }
  if (row.type === "HOLD_CAPTURED") return "Completed";
  if (row.type === "HOLD_RELEASED") return "Released";
  if (row.type === "HOLD_CREATED") return "Funds held";
  return statusLabel(row.type);
}

function ActivityList({
  rows,
  paymentMeta,
  onPayBill,
  onTopUp,
  filtered,
  onPayment,
  onTopUpDetails,
}: {
  rows: Transaction[];
  paymentMeta?: Record<string, PaymentSummary>;
  onPayment: (id: string, refund?: boolean) => void;
  onTopUpDetails: (row: Transaction) => void;
  onPayBill?: () => void;
  onTopUp?: () => void;
  filtered?: boolean;
}) {
  if (!rows.length) {
    return (
      <div className="empty-card" role="status">
        <span className="state-icon">
          <History size={22} />
        </span>
        <div>
          <h3>{filtered ? "No matching transactions" : "No transactions yet"}</h3>
          <p className="muted">
            {filtered
              ? "Try switching the filter above to see all wallet movements."
              : "Top up your wallet or pay a utility bill to see your ledger activity here."}
          </p>
        </div>
        {!filtered && (onTopUp || onPayBill) && (
          <div className="actions">
            {onTopUp && (
              <Button variant="primary" onClick={onTopUp}>
                <Plus size={16} />
                Top up wallet
              </Button>
            )}
            {onPayBill && (
              <Button onClick={onPayBill}>
                <Receipt size={16} />
                Pay a bill
              </Button>
            )}
          </div>
        )}
      </div>
    );
  }
  return (
    <table className="activity">
      <thead>
        <tr>
          <th scope="col">Transaction</th>
          <th scope="col">Date</th>
          <th scope="col">Amount</th>
        </tr>
      </thead>
      <tbody>
        {rows.map((row) => {
          const credit = row.direction === "CREDIT";
          const Icon = credit ? ArrowDownLeft : ArrowUpRight;
          const detail = row.paymentId ? paymentMeta?.[row.paymentId] : undefined;
          const title = activityTitle(row, detail);
          const tag = activityStatusLabel(row, detail);
          return (
            <tr key={row.id} className={row.paymentId || row.type === "TOP_UP" ? "payment-row" : undefined}
              onClick={row.paymentId ? () => onPayment(row.paymentId!, row.type === "REFUND") : row.type === "TOP_UP" ? () => onTopUpDetails(row) : undefined}>
              <td>
                <div className="entry">
                  <span className={credit ? "glyph credit" : "glyph"}>
                    <Icon size={16} />
                  </span>
                  <div>
                    {row.paymentId ? (
                      <button type="button" className="entry-link" onClick={(event) => { event.stopPropagation(); onPayment(row.paymentId!, row.type === "REFUND"); }}>
                        {title}
                      </button>
                    ) : row.type === "TOP_UP" ? (
                      <button type="button" className="entry-link" onClick={(event) => { event.stopPropagation(); onTopUpDetails(row); }}>
                        {title}
                      </button>
                    ) : (
                      <strong>{title}</strong>
                    )}
                    <div className="entry-meta">
                      <span className="type-tag">{tag}</span>
                      <small>{date.format(new Date(row.createdAt))}</small>
                    </div>
                  </div>
                </div>
              </td>
              <td>{date.format(new Date(row.createdAt))}</td>
              <td className={credit ? "amount-credit" : undefined}>
                {credit ? "+" : "−"}
                {money(row.amount)}
              </td>
            </tr>
          );
        })}
      </tbody>
    </table>
  );
}

function PaymentStatusCard({
  payment,
  busy,
  onRefresh,
  onReset,
  onViewActivity,
  onTopUp,
  isPreview = false,
}: {
  payment: Payment;
  busy?: boolean;
  onRefresh?: () => void;
  onReset?: () => void;
  onViewActivity?: () => void;
  onTopUp?: () => void;
  isPreview?: boolean;
}) {
  const tone = statusTone(payment.status);
  const failureInfo = describeFailure(payment.failureReason);
  const isInsufficientFunds = failureInfo?.code === "INSUFFICIENT_FUNDS";
  const isFinal =
    payment.status === "COMPLETED" ||
    payment.status === "REJECTED" ||
    payment.status === "REFUNDED";

  const headline =
    payment.status === "COMPLETED"
      ? "Payment completed"
      : payment.status === "UNKNOWN"
        ? "Awaiting biller confirmation"
        : payment.status === "REJECTED"
          ? "Payment rejected"
          : payment.status === "FAILED"
            ? "Payment failed"
            : payment.status === "REFUNDED"
              ? "Payment refunded"
              : "Processing payment";

  const summary =
    payment.status === "UNKNOWN"
      ? "The biller has yet to confirm the payment. Funds remain held."
      : failureInfo?.summary ||
        payment.message ||
        (payment.status === "COMPLETED"
          ? "Your bill payment has been settled and recorded in your ledger."
          : "Current status retrieved from PayLink.");

  return (
    <section
      className={`state-card compact ${tone}`}
      aria-label="Payment status"
    >
      <div className="state-head">
        <span className="state-icon">
          <StatusIcon status={payment.status} />
        </span>
        <div className="state-title-wrap">
          <span className="status-badge">{statusLabel(payment.status)}</span>
          <h2>{headline}</h2>
          <p className="muted">{summary}</p>
        </div>
      </div>

      <dl className="detail-list">
        <div>
          <dt>Reference</dt>
          <dd className="mono">{payment.reference}</dd>
        </div>
        <div>
          <dt>Total amount</dt>
          <dd>{money(payment.totalAmount)}</dd>
        </div>
        {failureInfo?.code && (
          <div>
            <dt>Reason code</dt>
            <dd className="mono">{failureInfo.code}</dd>
          </div>
        )}
      </dl>

      <div className="actions">
        {isInsufficientFunds && onTopUp && (
          <Button variant="primary" disabled={busy} onClick={onTopUp}>
            <Plus size={16} />
            Top up wallet
          </Button>
        )}
        {!isFinal && onRefresh && !isPreview && (
          <Button
            variant={isInsufficientFunds ? "secondary" : "primary"}
            disabled={busy}
            onClick={onRefresh}
          >
            <RefreshCw size={15} className={busy ? "spin" : undefined} />
            {busy ? "Refreshing…" : "Refresh status"}
          </Button>
        )}
        {isFinal && onRefresh && !isPreview && (
          <Button variant="secondary" disabled={busy} onClick={onRefresh}>
            <RefreshCw size={15} className={busy ? "spin" : undefined} />
            Refresh status
          </Button>
        )}
        {onReset && (
          <Button
            variant={isFinal && !isInsufficientFunds ? "primary" : "ghost"}
            disabled={busy}
            onClick={onReset}
          >
            Pay another bill
          </Button>
        )}
        {onViewActivity && (
          <Button
            variant="secondary"
            className="subtle-action-button"
            disabled={busy}
            onClick={onViewActivity}
          >
            View in Activity
          </Button>
        )}
      </div>
    </section>
  );
}

function ThemeSwitch() {
  const { resolvedTheme, setTheme } = useTheme();
  return (
    <Button
      variant="ghost"
      className="icon-button"
      aria-label="Toggle light or dark mode"
      onClick={() => setTheme(resolvedTheme === "light" ? "dark" : "light")}
    >
      <Sun className="show-dark" size={19} />
      <Moon className="show-light" size={19} />
    </Button>
  );
}

export function WalletApp({ initialCollapsed = false }: { initialCollapsed?: boolean }) {
  const [ready, setReady] = useState(false),
    [customer, setCustomer] = useState<Customer | null>(null),
    [page, setPage] = useState<Page>("Wallet"),
    [navHistory, setNavHistory] = useState<Page[]>([]);
  const [authMode, setAuthMode] = useState<"register" | "signin">("register");
  const [selectedPayment, setSelectedPayment] = useState<string | null>(null);
  const [selectedTopUp, setSelectedTopUp] = useState<Transaction | null>(null);
  const [refundOpenedFromPayment, setRefundOpenedFromPayment] = useState(false);
  const [selectedLiveRefund, setSelectedLiveRefund] = useState(false);
  const [unread, setUnread] = useState(0);
  const [collapsed, setCollapsed] = useState(initialCollapsed),
    [drawer, setDrawer] = useState(false),
    [preview, setPreview] = useState(false),
    [previewCustomer, setPreviewCustomer] = useState<Customer | null>(null),
    [previewLoading, setPreviewLoading] = useState(false),
    [previewError, setPreviewError] = useState("");
  const [balance, setBalance] = useState<Balance | null>(null),
    [rows, setRows] = useState<Transaction[]>([]),
    [historyPage, setHistoryPage] = useState(0),
    [activityFilter, setActivityFilter] = useState<ActivityFilter>("ALL"),
    [historyLoading, setHistoryLoading] = useState(false),
    [historyError, setHistoryError] = useState("");
  const [revision, setRevision] = useState(0),
    [topUpOpen, setTopUpOpen] = useState(false),
    [amount, setAmount] = useState("");
  const [busy, setBusy] = useState(false),
    [error, setError] = useState(""),
    [notice, setNotice] = useState("");
  const [billers, setBillers] = useState<Biller[]>([]),
    [catalogLoading, setCatalogLoading] = useState(false),
    [catalogError, setCatalogError] = useState(""),
    [catalogRefresh, setCatalogRefresh] = useState(0);
  const [billerId, setBillerId] = useState(""),
    [serviceId, setServiceId] = useState(""),
    [fields, setFields] = useState<Record<string, string>>({});
  const [quote, setQuote] = useState<Inquiry | null>(null),
    [payment, setPayment] = useState<Payment | null>(null);
  const [paymentAttempt, setPaymentAttempt] = useState<Attempt<Pay> | null>(
      null,
    ),
    [topUpAttempt, setTopUpAttempt] = useState<Attempt<TopUp> | null>(null);
  const [verificationSubmitted, setVerificationSubmitted] = useState(false);
  const [verificationStatus, setVerificationStatus] = useState<{
    verificationLevel: string;
    requestId: string | null;
    status: string | null;
    documentRef: string | null;
    rejectionReason: string | null;
    createdAt: string | null;
    decidedAt: string | null;
  } | null>(null);
  const [verificationRefresh, setVerificationRefresh] = useState(0);
  const seenNotificationIds = useRef<Set<string> | null>(null);
  const lastCustomerId = useRef<string | null>(null);
  const [paymentMeta, setPaymentMeta] = useState<Record<string, PaymentSummary>>({});
  const fetchedMeta = useRef<Set<string>>(new Set());
  const lock = useRef(false),
    pane = useRef<HTMLElement>(null);
  const historyLoadedKey = useRef<string | null>(null);

  const activeAccount = preview ? previewCustomer : customer;
  const storagePrefix = preview ? "paylink-preview" : "paylink";

  const service = billers
    .find((item) => item.id === billerId)
    ?.services.find((item) => item.id === serviceId);
  const selectedBiller = billers.find((item) => item.id === billerId);

  function loadAccountRecovery(
    account: Customer | null,
    isPreviewAccount: boolean,
  ) {
    if (!account) {
      setPaymentAttempt(null);
      setTopUpAttempt(null);
      setPayment(null);
      return;
    }
    const prefix = isPreviewAccount ? "paylink-preview" : "paylink";
    const pending = read<Attempt<Pay>>(`${prefix}-pay:${account.walletId}`);
    setPaymentAttempt(pending);
    setTopUpAttempt(
      read<Attempt<TopUp>>(`${prefix}-topup:${account.walletId}`),
    );
    const result = read<Payment>(`${prefix}-result:${account.walletId}`);
    setPayment(result);

  }

  useEffect(() => {
    const hydrate = setTimeout(() => {
      const saved = read<Customer>("paylink-wallet");
      setCustomer(saved);
      if (saved) {
        const pending = read<Attempt<Pay>>("paylink-pay:" + saved.walletId);
        setPaymentAttempt(pending);
        setTopUpAttempt(
          read<Attempt<TopUp>>("paylink-topup:" + saved.walletId),
        );
        const result = read<Payment>("paylink-result:" + saved.walletId);
        setPayment(result);
      }
      setReady(true);
    }, 0);
    return () => clearTimeout(hydrate);
  }, []);

  useEffect(() => {
    if (!activeAccount) return;
    let active = true;
    const key = `${activeAccount.walletId}:${historyPage}`;
    const firstLoad = historyLoadedKey.current !== key;
    const start = setTimeout(() => {
      if (firstLoad) setHistoryLoading(true);
      setHistoryError("");
      Promise.all([
        api<Balance>(`/wallets/${activeAccount.walletId}/balance`),
        api<Transaction[]>(
          `/wallets/${activeAccount.walletId}/transactions?page=${historyPage}&size=10`,
        ),
      ])
        .then(([nextBalance, activity]) => {
          if (active) {
            setBalance(nextBalance);
            setRows(activity);
            historyLoadedKey.current = key;
          }
        })
        .catch((e) => {
          if (active) setHistoryError(messageOf(e));
        })
        .finally(() => {
          if (active) setHistoryLoading(false);
        });
    }, 0);
    return () => {
      active = false;
      clearTimeout(start);
    };
  }, [activeAccount, historyPage, revision]);

  useEffect(() => {
    if (!activeAccount) return;
    const refresh = () => {
      if (document.visibilityState === "visible") setRevision(n => n + 1);
    };
    const timer = window.setInterval(refresh, 15000);
    document.addEventListener("visibilitychange", refresh);
    window.addEventListener("focus", refresh);
    return () => {
      window.clearInterval(timer);
      document.removeEventListener("visibilitychange", refresh);
      window.removeEventListener("focus", refresh);
    };
  }, [activeAccount]);

  useEffect(() => {
    if (!activeAccount || !payment || !["INITIATED", "FUNDS_HELD", "SENT_TO_BILLER", "UNKNOWN"].includes(payment.status)) return;
    let active = true;
    let inFlight = false;
    const paymentId = payment.paymentId;
    const previousStatus = payment.status;
    const key = `${storagePrefix}-result:${activeAccount.walletId}`;
    const refreshPending = async () => {
      if (!active || inFlight || document.visibilityState !== "visible") return;
      inFlight = true;
      try {
        const updated = await api<Payment>(`/payments/${paymentId}`);
        if (!active || updated.paymentId !== paymentId) return;
        if (updated.status !== previousStatus) {
          setPayment(updated);
          localStorage.setItem(key, JSON.stringify(updated));
          setRevision(n => n + 1);
          if (updated.status === "COMPLETED") toast.success(`Payment ${updated.reference} completed.`);
          else if (["FAILED", "REJECTED"].includes(updated.status)) toast.error(`Payment ${updated.reference} ${updated.status.toLowerCase()}.`);
          else if (updated.status === "REFUNDED") toast.success(`Payment ${updated.reference} refunded.`);
          else toast.info(`Payment ${updated.reference}: ${statusLabel(updated.status)}.`);
        }
      } catch {
        // The next poll retries without interrupting the current screen.
      } finally { inFlight = false; }
    };
    const timer = window.setInterval(() => { void refreshPending(); }, 5000);
    window.addEventListener("focus", refreshPending);
    return () => { active = false; window.clearInterval(timer); window.removeEventListener("focus", refreshPending); };
  }, [activeAccount, payment, storagePrefix]);

  useEffect(() => {
    let active = true;
    const start = setTimeout(() => {
      if (!activeAccount) {
        setUnread(0);
        seenNotificationIds.current = null;
        lastCustomerId.current = null;
        return;
      }
      if (lastCustomerId.current !== activeAccount.customerId) {
        seenNotificationIds.current = null;
        lastCustomerId.current = activeAccount.customerId;
      }
      api<{ unread: number; items: { id: string; body: string }[] }>(
        "/workspace/inbox?tab=unread&page=0",
        undefined,
        undefined,
        preview,
      )
        .then((value) => {
          if (!active) return;
          const items = value.items ?? [];
          if (seenNotificationIds.current === null) {
            seenNotificationIds.current = new Set(items.map((item) => item.id));
          } else {
            for (const item of items) {
              if (!seenNotificationIds.current.has(item.id)) {
                seenNotificationIds.current.add(item.id);
                toast.info(item.body);
              }
            }
          }
          setUnread(value.unread + (preview ? previewUnread() : 0));
        })
        .catch(() => {
          if (active) setUnread(0);
        });
    }, 0);
    return () => {
      active = false;
      clearTimeout(start);
    };
  }, [activeAccount, preview, revision]);

  useEffect(() => {
    if (!activeAccount) return;
    let active = true;
    api<{ verificationLevel: string }>(`/customers/${activeAccount.customerId}`)
      .then((profile) => {
        if (!active || !profile?.verificationLevel) return;
        if (profile.verificationLevel !== activeAccount.verificationLevel) {
          const updated = { ...activeAccount, verificationLevel: profile.verificationLevel };
          if (preview) {
            setPreviewCustomer(updated);
          } else {
            setCustomer(updated);
            localStorage.setItem("paylink-wallet", JSON.stringify(updated));
          }
        }
      })
      .catch(() => {});
    return () => { active = false; };
  }, [activeAccount, preview, revision, page, verificationRefresh]);

  useEffect(() => {
    if (!activeAccount || page !== "Verification") return;
    let active = true;
    api<{
      verificationLevel: string;
      requestId: string | null;
      status: string | null;
      documentRef: string | null;
      rejectionReason: string | null;
      createdAt: string | null;
      decidedAt: string | null;
    }>(`/customers/${activeAccount.customerId}/verification-requests/latest`)
      .then((latest) => {
        if (!active) return;
        setVerificationStatus(latest);
        setVerificationSubmitted(latest.status === "PENDING");
        if (latest.verificationLevel && latest.verificationLevel !== activeAccount.verificationLevel) {
          const updated = { ...activeAccount, verificationLevel: latest.verificationLevel };
          if (preview) setPreviewCustomer(updated);
          else {
            setCustomer(updated);
            localStorage.setItem("paylink-wallet", JSON.stringify(updated));
          }
        }
      })
      .catch(() => {});
    return () => { active = false; };
  }, [activeAccount, page, preview, revision, verificationRefresh]);

  useEffect(() => {
    if (!activeAccount) return;
    const ids = Array.from(
      new Set(
        rows
          .map((r) => r.paymentId)
          .filter((id): id is string => Boolean(id)),
      ),
    );
    const toFetch = ids.filter((id) => {
      const existing = paymentMeta[id];
      if (!existing) return !fetchedMeta.current.has(id);
      return ["INITIATED", "FUNDS_HELD", "SENT_TO_BILLER", "UNKNOWN"].includes(
        existing.status,
      );
    });
    if (!toFetch.length) return;
    let active = true;
    for (const id of toFetch) {
      fetchedMeta.current.add(id);
      api<PaymentSummary>(`/workspace/payments/${id}`, undefined, undefined, preview)
        .then((detail) => {
          if (!active) return;
          setPaymentMeta((prev) => ({ ...prev, [id]: detail }));
        })
        .catch(() => {
          fetchedMeta.current.delete(id);
        });
    }
    return () => {
      active = false;
    };
  }, [activeAccount, preview, rows, paymentMeta, revision]);

  useEffect(() => {
    if (!activeAccount) return;
    const tick = () => {
      if (document.visibilityState === "visible") setRevision((n) => n + 1);
    };
    const timer = window.setInterval(tick, 10000);
    window.addEventListener("focus", tick);
    return () => {
      window.clearInterval(timer);
      window.removeEventListener("focus", tick);
    };
  }, [activeAccount]);

  useEffect(() => {
    if (page !== "Pay bill" || !activeAccount) return;
    let active = true;
    const start = setTimeout(() => {
      setCatalogLoading(true);
      api<Biller[]>("/billers")
        .then((items) => {
          if (active) {
            setCatalogError("");
            setBillers(items.filter((biller) => biller.active));
          }
        })
        .catch((e) => {
          if (active) setCatalogError(messageOf(e));
        })
        .finally(() => {
          if (active) setCatalogLoading(false);
        });
    }, 0);
    return () => {
      active = false;
      clearTimeout(start);
    };
  }, [page, activeAccount, catalogRefresh]);

  function navigate(next: Page, options?: { resetSub?: boolean }) {
    if (lock.current) return;
    if (next !== page) {
      setNavHistory((prev) => [...prev.slice(-19), page]);
    }
    setPage(next);
    setDrawer(false);
    setError("");
    setNotice("");
    if (next === "Wallet" || options?.resetSub) {
      setHistoryPage(0);
    }
    if (options?.resetSub && next === "Pay bill") {
      setQuote(null);
    }
    pane.current?.scrollTo?.({ top: 0 });
  }

  function openPayment(id: string, refund = false) {
    setRefundOpenedFromPayment(page === "Payment details" && selectedPayment === id && refund);
    if (page === "Payment details" && selectedPayment === id && refund !== selectedLiveRefund) {
      setSelectedLiveRefund(refund);
      pane.current?.scrollTo?.({ top: 0 });
      return;
    }
    setSelectedLiveRefund(refund);
    setSelectedPayment(id);
    navigate("Payment details");
  }

  function openTopUp(row: Transaction) {
    setSelectedTopUp(row);
    navigate("Top-up details");
  }

  function hasSubState() {
    if (page === "Pay bill" && (payment || quote)) return true;
    if (page === "Activity" && historyPage > 0) return true;
    if (page === "Verification" && verificationSubmitted) return true;
    return false;
  }

  const canGoBack =
    !busy && (hasSubState() || navHistory.length > 0 || page !== "Wallet");

  function goBack() {
    if (lock.current || !canGoBack) return;
    setError("");
    setNotice("");

    if (page === "Pay bill") {
      if (payment) {
        rememberPayment(null);
        pane.current?.scrollTo?.({ top: 0 });
        return;
      }
      if (quote) {
        setQuote(null);
        pane.current?.scrollTo?.({ top: 0 });
        return;
      }
    }

    if (page === "Activity" && historyPage > 0) {
      setHistoryPage((p) => Math.max(0, p - 1));
      pane.current?.scrollTo?.({ top: 0 });
      return;
    }

    if (page === "Verification" && verificationSubmitted) {
      setVerificationSubmitted(false);
      pane.current?.scrollTo?.({ top: 0 });
      return;
    }

    if (page === "Payment details" && selectedLiveRefund && refundOpenedFromPayment) {
      setSelectedLiveRefund(false);
      pane.current?.scrollTo?.({ top: 0 });
      return;
    }

    if (navHistory.length > 0) {
      const previous = navHistory[navHistory.length - 1];
      setNavHistory((prev) => prev.slice(0, -1));
      setPage(previous);
      pane.current?.scrollTo?.({ top: 0 });
      return;
    }

    if (page !== "Wallet") {
      setPage("Wallet");
      pane.current?.scrollTo?.({ top: 0 });
    }
  }

  function toggleSidebar() {
    const value = !collapsed;
    setCollapsed(value);
    document.cookie = `paylink-collapsed=${value}; Path=/; SameSite=Lax`;
  }

  async function run(action: () => Promise<void>) {
    if (lock.current) return;
    lock.current = true;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await action();
    } catch (e) {
      setError(messageOf(e));
    } finally {
      lock.current = false;
      setBusy(false);
    }
  }

  function register(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    void run(async () => {
      const tid = toast.loading("Creating your PayLink wallet…");
      try {
        const account = await api<Customer>("/customers", {
          name: data.get("name"),
          phone: data.get("phone"),
          email: data.get("email") || null,
        });
        localStorage.setItem("paylink-wallet", JSON.stringify(account));
        setCustomer(account);
        toast.success("Wallet created and ready.", { id: tid });
      } catch (e) {
        showFailureToast(e, tid);
        throw e;
      }
    });
  }

  function signIn(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const identifier = String(data.get("identifier") ?? "").trim();
    if (!identifier) return;
    void run(async () => {
      const tid = toast.loading("Opening your PayLink wallet…");
      try {
        const account = await api<Customer>("/customers/sign-in", { identifier });
        localStorage.setItem("paylink-wallet", JSON.stringify(account));
        setCustomer(account);
        loadAccountRecovery(account, false);
        toast.success("Signed in to your wallet.", { id: tid });
      } catch (e) {
        showFailureToast(e, tid);
        throw e;
      }
    });
  }

  function saveTopUp(attempt: Attempt<TopUp> | null) {
    setTopUpAttempt(attempt);
    if (!activeAccount) return;
    const key = `${storagePrefix}-topup:${activeAccount.walletId}`;
    if (attempt) localStorage.setItem(key, JSON.stringify(attempt));
    else localStorage.removeItem(key);
  }

  function topUp(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const normalized = decimal(amount);
    if (!topUpAttempt && !normalized) {
      const msg =
        "Enter an amount greater than zero with up to two decimal places.";
      setError(msg);
      toast.error(msg);
      return;
    }

    if (!activeAccount) return;
    void run(async () => {
      const ref = topUpAttempt?.key ?? crypto.randomUUID();
      const attempt = beginAttempt<TopUp>(
        topUpAttempt,
        {
          amount: normalized ?? "",
          method: "CARD",
          reference: ref,
          cardToken: "paylink-demo-card",
        },
        () => ref,
      );
      saveTopUp(attempt);
      const tid = toast.loading("Processing card top-up…");
      try {
        const next = await api<Balance>(
          `/wallets/${activeAccount.walletId}/top-ups`,
          attempt.payload,
        );
        saveTopUp(null);
        setBalance(next);
        setAmount("");
        setTopUpOpen(false);
        setHistoryPage(0);
        setRevision((n) => n + 1);
        setNotice("Top-up complete.");
        toast.success(
          `Top-up complete. Balance: ${money(next.available)}.`,
          { id: tid },
        );
      } catch (e) {
        if (!uncertain(e)) {
          saveTopUp(null);
          showFailureToast(e, tid);
        } else {
          toast.info(
            "Connection interrupted. Retry the same top-up to verify.",
            { id: tid },
          );
        }
        throw e;
      }
    });
  }

  function inquire(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!activeAccount) return;
    let input = fields;
    if (selectedBiller?.code === "TOPUPNET") {
      const normalized = decimal(fields.amount ?? "");
      if (!normalized) {
        const message = "Enter a valid top-up amount with up to two decimal places.";
        setError(message);
        toast.error(message);
        return;
      }
      input = { ...fields, amount: normalized };
      setFields(input);
    }
    void run(async () => {
      setQuote(null);
      const tid = toast.loading("Checking bill with biller…");
      try {
        const nextQuote = await api<Inquiry>("/payments/inquiry", {
          customerId: activeAccount.customerId,
          billerId,
          serviceId,
          customerInput: input,
        });
        setQuote(nextQuote);
        toast.success("Bill summary ready for review.", { id: tid });
      } catch (e) {
        showFailureToast(e, tid);
        throw e;
      }
    });
  }

  function savePayment(attempt: Attempt<Pay> | null) {
    setPaymentAttempt(attempt);
    if (!activeAccount) return;
    const key = `${storagePrefix}-pay:${activeAccount.walletId}`;
    if (attempt) localStorage.setItem(key, JSON.stringify(attempt));
    else localStorage.removeItem(key);
  }

  function rememberPayment(result: Payment | null) {
    setPayment(result);
    if (!activeAccount) return;
    const key = `${storagePrefix}-result:${activeAccount.walletId}`;
    if (result) localStorage.setItem(key, JSON.stringify(result));
    else localStorage.removeItem(key);
  }

  function pay() {
    if (!activeAccount || (!quote && !paymentAttempt)) return;
    void run(async () => {
      const attempt = beginAttempt(paymentAttempt, {
        customerId: activeAccount.customerId,
        walletId: activeAccount.walletId,
        billerId,
        serviceId,
        billAmount: quote?.billAmount ?? "",
        customerInput: fields,
      });
      savePayment(attempt);
      const tid = toast.loading("Sending payment…");
      try {
        const result = await api<Payment>(
          "/payments",
          attempt.payload,
          attempt.key,
        );
        rememberPayment(result);
        savePayment(null);
        setQuote(null);
        setRevision((n) => n + 1);
        if (result.status === "COMPLETED") {
          toast.success(`Payment completed (${result.reference}).`, { id: tid });
        } else if (result.status === "UNKNOWN") {
          toast.info("Payment pending biller confirmation. Funds held.", {
            id: tid,
          });
        } else if (
          result.status === "FAILED" ||
          result.status === "REJECTED"
        ) {
          toast.error(
            describeFailure(result.failureReason)?.summary ??
              `Payment ${result.status.toLowerCase()}.`,
            { id: tid },
          );
        } else {
          toast.info(`Payment status: ${statusLabel(result.status)}.`, {
            id: tid,
          });
        }
      } catch (e) {
        if (!uncertain(e)) {
          savePayment(null);
          showFailureToast(e, tid);
        } else {
          toast.info(
            "Submission status unclear. Retry safely with the same idempotency key.",
            { id: tid },
          );
        }
        throw e;
      }
    });
  }

  function refreshPaymentStatus() {
    if (!payment) return;
    void run(async () => {
      const tid = toast.loading("Refreshing payment status…");
      try {
        const updated = await api<Payment>("/payments/" + payment.paymentId);
        rememberPayment(updated);
        setRevision((n) => n + 1);
        if (updated.status === "COMPLETED") {
          toast.success("Payment confirmed and completed.", { id: tid });
        } else if (updated.status === "UNKNOWN") {
          toast.info("Still awaiting biller confirmation.", { id: tid });
        } else if (updated.status === "REFUNDED") {
          toast.success("Payment refunded to your wallet.", { id: tid });
        } else if (
          updated.status === "FAILED" ||
          updated.status === "REJECTED"
        ) {
          toast.error(`Payment ${updated.status.toLowerCase()}.`, { id: tid });
        } else {
          toast.info(`Status: ${statusLabel(updated.status)}.`, { id: tid });
        }
      } catch (e) {
        showFailureToast(e, tid);
        throw e;
      }
    });
  }

  function verify(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const documentRef = String(
      new FormData(event.currentTarget).get("documentRef") ?? "",
    );

    if (!activeAccount) return;
    void run(async () => {
      const tid = toast.loading("Submitting verification request…");
      try {
        await api(
          `/customers/${activeAccount.customerId}/verification-requests`,
          { documentRef },
        );
        setVerificationSubmitted(true);
        setVerificationRefresh((n) => n + 1);
        setRevision((n) => n + 1);
        setNotice("Verification request submitted.");
        toast.success("Verification request submitted for review.", { id: tid });
      } catch (e) {
        showFailureToast(e, tid);
        throw e;
      }
    });
  }

  async function loadPreviewAccount() {
    setPreviewLoading(true);
    setPreviewError("");
    const tid = toast.loading("Loading isolated preview wallet…");
    try {
      const account = await api<Customer>("/preview/account");
      setPreviewCustomer(account);
      loadAccountRecovery(account, true);
      toast.success("Preview wallet ready.", { id: tid });
    } catch (e) {
      const msg = messageOf(e);
      setPreviewError(msg);
      toast.error(msg, { id: tid });
    } finally {
      setPreviewLoading(false);
    }
  }

  function switchMode() {
    if (lock.current) return;
    const entering = !preview;
    setPreview(entering);
    setNavHistory([]);
    setPage("Wallet");
    setDrawer(false);
    setError("");
    setNotice("");
    setHistoryPage(0);
    setActivityFilter("ALL");
    setQuote(null);
    setBalance(null);
    setRows([]);
    if (entering) {
      if (previewCustomer) {
        loadAccountRecovery(previewCustomer, true);
        toast.info("Switched to isolated preview wallet.");
      } else {
        setPaymentAttempt(null);
        setTopUpAttempt(null);
        setPayment(null);
        void loadPreviewAccount();
      }
    } else {
      loadAccountRecovery(customer, false);
      toast.info("Returned to live wallet.");
    }
  }

  const navList = (
    <nav aria-label="Main navigation">
      {nav.map(({ page: label, icon: Icon }) => (
        <Button
          variant="ghost"
          key={label}
          title={label}
          aria-label={label}
          aria-current={page === label ? "page" : undefined}
          disabled={label === "Notifications" && !activeAccount}
          onClick={() => navigate(label, { resetSub: true })}
        >
          <Icon size={19} />
          <span>{label}{label === "Notifications" && unread > 0 && <small className="unread-count">{unread}</small>}</span>
        </Button>
      ))}
      <div className="support-nav-label">Support view</div>
      <Button variant="ghost" aria-current={page === "Refunds" ? "page" : undefined}
        onClick={() => navigate("Refunds")}><ShieldCheck size={19} /><span>Refunds</span></Button>
      <Button variant="ghost" aria-current={page === "Verification requests" ? "page" : undefined} onClick={() => navigate("Verification requests")}><ShieldCheck size={19} /><span>Verification requests</span></Button>
    </nav>
  );

  const displaying = balance;
  const activityRows = groupActivityRows(rows);
  const filteredActivity =
    activityFilter === "ALL"
      ? activityRows
      : activityFilter === "PAYMENT"
        ? activityRows.filter((r) =>
            ["HOLD_CAPTURED", "HOLD_CREATED", "PAYMENT", "PAYMENT_CHARGE"].includes(
              r.type,
            ),
          )
        : activityFilter === "REFUND"
          ? activityRows.filter((r) => ["HOLD_RELEASED", "REFUND"].includes(r.type))
          : activityRows.filter((r) => r.type === activityFilter);

  const subCrumb = (() => {
    if (page === "Wallet" && ready && !customer && !preview)
      return { label: "Open your wallet" };
    if (page === "Pay bill") {
      if (payment) return { label: statusLabel(payment.status) };
      if (paymentAttempt) return { label: "Check submission" };
      if (quote) return { label: "Review payment" };
    }
    if (page === "Activity" && historyPage > 0) {
      return { label: `Page ${historyPage + 1}` };
    }
    if (page === "Verification" && verificationSubmitted) {
      return { label: "Request submitted" };
    }
    return null;
  })();

  const tierLabel = activeAccount?.verificationLevel || "BASIC";

  return (
    <div className={collapsed ? "shell collapsed" : "shell"}>
      <aside className="sidebar">
        <div className="wordmark" role="img" aria-label="PayLink">
          <span className="wordmark-full">PayLink</span>
          <span className="wordmark-short" aria-hidden="true">
            PL
          </span>
        </div>
        {navList}
        <div className="sidebar-bottom">
          <Button
            variant="ghost"
            title={preview ? "Exit preview" : "Preview mode"}
            onClick={switchMode}
            aria-label={preview ? "Exit preview" : "Enter preview"}
          >
            <Banknote size={19} />
            <span>{preview ? "Exit preview" : "Preview mode"}</span>
          </Button>
          <Button
            variant="ghost"
            title={collapsed ? "Expand sidebar" : "Collapse sidebar"}
            aria-label={collapsed ? "Expand sidebar" : "Collapse sidebar"}
            aria-expanded={!collapsed}
            onClick={toggleSidebar}
          >
            {collapsed ? (
              <PanelLeftOpen size={19} />
            ) : (
              <PanelLeftClose size={19} />
            )}
            <span>Collapse</span>
          </Button>
        </div>
      </aside>

      <div className="workspace">
        <header className="toolbar">
          <div className="toolbar-left">
            <Button
              className="mobile-menu icon-button"
              variant="ghost"
              aria-label="Open navigation"
              onClick={() => setDrawer(true)}
            >
              <Menu size={22} />
            </Button>
            <Button
              variant="ghost"
              className="back-button"
              aria-label="Go back"
              disabled={!canGoBack}
              onClick={goBack}
            >
              <ArrowLeft size={16} />
              <span>Back</span>
            </Button>
            <nav className="breadcrumbs" aria-label="Breadcrumb">
              <button
                type="button"
                className="crumb-link"
                onClick={() => navigate("Wallet", { resetSub: true })}
              >
                PayLink
              </button>
              <ChevronRight size={14} className="crumb-sep" />
              {page === "Payment details" || page === "Top-up details" ? (
                <>
                  <button type="button" className="crumb-link" onClick={() => navigate("Activity")}>Activity</button>
                  <ChevronRight size={14} className="crumb-sep" />
                  <span className="crumb-current" aria-current="page">{page}</span>
                </>
              ) : subCrumb ? (
                <>
                  <button
                    type="button"
                    className="crumb-link"
                    onClick={() => navigate(page, { resetSub: true })}
                  >
                    {page}
                  </button>
                  <ChevronRight size={14} className="crumb-sep" />
                  <span className="crumb-current" aria-current="page">
                    {subCrumb.label}
                  </span>
                </>
              ) : (
                <span className="crumb-current" aria-current="page">
                  {page}
                </span>
              )}
            </nav>
          </div>
          <ThemeSwitch />
        </header>

        <main
          className="pane"
          ref={pane}
          tabIndex={0}
          aria-label="Wallet workspace"
        >
          <div className="content">
            <div className="heading">
              <div className="heading-row">
                <h1>
                  {page === "Wallet" && ready && !customer && !preview
                    ? "Open your wallet"
                    : page}
                </h1>
                {(customer || preview) && page === "Wallet" && (
                  <span
                    className={
                      tierLabel === "VERIFIED"
                        ? "tier-pill verified"
                        : "tier-pill"
                    }
                  >
                    <ShieldCheck size={14} />
                    {tierLabel} tier
                  </span>
                )}
              </div>
              <p>
                {page === "Wallet"
                  ? "Check your balance and manage your money."
                  : page === "Pay bill"
                    ? "Check your bill before paying from your wallet."
                    : page === "Activity"
                      ? "Review movements in your wallet."
                      : page === "Notifications" ? "Review payment updates and manage read status."
                        : page === "Payment details" ? "Review the payment breakdown and status history."
                        : page === "Top-up details" ? "Review this wallet credit and its reference."
                        : page === "Verification requests" ? "Review customer verification submissions."
                        : page === "Refunds" ? "Review refund requests and decisions."
                        : "Request a wallet verification upgrade."}
              </p>
            </div>

            {error && !topUpOpen && (
              <div className="feedback danger" role="alert">
                <AlertCircle size={18} />
                <span>{error}</span>
              </div>
            )}
            {notice && (
              <div className="feedback success" role="status">
                <CheckCircle2 size={18} />
                <span>{notice}</span>
              </div>
            )}

            {!ready || (preview && previewLoading) ? (
              <div className="state-card compact" role="status">
                <div className="state-head">
                  <span className="state-icon">
                    <Loader2 size={20} className="spin" />
                  </span>
                  <div className="state-title-wrap">
                    <h2>
                      {preview
                        ? "Loading preview wallet…"
                        : "Loading wallet…"}
                    </h2>
                    <p className="muted">
                      {preview
                        ? "Connecting to the isolated preview ledger."
                        : "Preparing your PayLink session and balances."}
                    </p>
                  </div>
                </div>
                <div className="skeleton-list">
                  <div className="skeleton-row" />
                  <div className="skeleton-row" />
                </div>
              </div>
            ) : preview && previewError && !previewCustomer ? (
              <div className="state-card compact danger" role="alert">
                <div className="state-head">
                  <span className="state-icon">
                    <AlertCircle size={20} />
                  </span>
                  <div className="state-title-wrap">
                    <h2>Preview wallet unavailable</h2>
                    <p className="muted">{previewError}</p>
                  </div>
                </div>
                <div className="actions">
                  <Button
                    variant="primary"
                    onClick={() => void loadPreviewAccount()}
                  >
                    <RefreshCw size={15} />
                    Retry
                  </Button>
                  <Button variant="ghost" onClick={switchMode}>
                    Exit preview
                  </Button>
                </div>
              </div>
            ) : !activeAccount ? (
              <div className="form-card">
                {authMode === "register" ? (
                  <form className="form in-card" onSubmit={register}>
                    <Label htmlFor="name">Full name</Label>
                    <Input id="name" name="name" autoComplete="name" required />
                    <Label htmlFor="phone">Mobile number</Label>
                    <Input
                      id="phone"
                      name="phone"
                      type="tel"
                      autoComplete="tel"
                      required
                    />
                    <Label htmlFor="email">Email (optional)</Label>
                    <Input
                      id="email"
                      name="email"
                      type="email"
                      autoComplete="email"
                    />
                    <div className="button-row">
                      <Button variant="primary" disabled={busy}>
                        {busy ? "Creating wallet…" : "Create wallet"}
                      </Button>
                      <Button
                        type="button"
                        variant="secondary"
                        className="subtle-action-button"
                        onClick={() => { setError(""); setAuthMode("signin"); }}
                      >
                        Sign in to existing wallet
                      </Button>
                      <Button
                        type="button"
                        variant="secondary"
                        className="subtle-action-button"
                        onClick={switchMode}
                      >
                        Explore a sample wallet
                      </Button>
                    </div>
                  </form>
                ) : (
                  <form className="form in-card" onSubmit={signIn}>
                    <Label htmlFor="identifier">Email or mobile number</Label>
                    <Input
                      id="identifier"
                      name="identifier"
                      autoComplete="username"
                      placeholder="01012345678 or name@example.com"
                      required
                    />
                    <div className="button-row">
                      <Button variant="primary" disabled={busy}>
                        {busy ? "Signing in…" : "Sign in"}
                      </Button>
                      <Button
                        type="button"
                        variant="secondary"
                        className="subtle-action-button"
                        onClick={() => { setError(""); setAuthMode("register"); }}
                      >
                        Create a new wallet
                      </Button>
                      <Button
                        type="button"
                        variant="secondary"
                        className="subtle-action-button"
                        onClick={switchMode}
                      >
                        Explore a sample wallet
                      </Button>
                    </div>
                  </form>
                )}
              </div>
            ) : (
              <>
                {page === "Wallet" && (
                  <section className="balance" aria-label="Wallet balances">
                    <div>
                      <p className="muted">Available balance</p>
                      <strong className="amount">
                        {displaying ? money(displaying.available) : "—"}
                      </strong>
                    </div>
                    <div className="held">
                      <p className="muted">Held for pending payments</p>
                      <strong>
                        {displaying ? money(displaying.held) : "—"}
                      </strong>
                    </div>
                    <div className="actions">
                      <Button
                        variant="primary"
                        onClick={() => navigate("Pay bill")}
                      >
                        <Receipt size={17} />
                        Pay bill
                      </Button>
                      <Button
                        onClick={() => {
                          setError("");
                          setTopUpOpen(true);
                        }}
                      >
                        <Plus size={18} />
                        Top up
                      </Button>
                    </div>
                  </section>
                )}

                {(page === "Wallet" || page === "Activity") && (
                  <section className="activity-section">
                    <div className="section-head">
                      <h2>
                        {page === "Wallet" ? "Recent activity" : "Transactions"}
                      </h2>
                      {page === "Wallet" ? (
                        <Button
                          variant="secondary"
                          className="subtle-action-button"
                          onClick={() => navigate("Activity")}
                        >
                          View all <ChevronRight size={16} />
                        </Button>
                      ) : (
                        <div
                          className="filter-bar"
                          role="group"
                          aria-label="Filter transactions"
                        >
                          {(
                            [
                              ["ALL", "All"],
                              ["PAYMENT", "Payments"],
                              ["TOP_UP", "Top-ups"],
                              ["REFUND", "Refunds"],
                            ] as const
                          ).map(([value, label]) => (
                            <button
                              key={value}
                              type="button"
                              className={
                                activityFilter === value
                                  ? "filter-chip active"
                                  : "filter-chip"
                              }
                              onClick={() => {
                                setActivityFilter(value);
                                setHistoryPage(0);
                              }}
                            >
                              {label}
                            </button>
                          ))}
                        </div>
                      )}
                    </div>

                    {historyError ? (
                      <div className="state-card danger" role="alert">
                        <div className="state-head">
                          <span className="state-icon">
                            <AlertCircle size={20} />
                          </span>
                          <div className="state-title-wrap">
                            <h3>Could not load activity</h3>
                            <p className="muted">{historyError}</p>
                          </div>
                        </div>
                        <div className="actions">
                          <Button
                            variant="primary"
                            onClick={() => {
                              toast.info("Retrying activity fetch…");
                              setRevision((n) => n + 1);
                            }}
                          >
                            <RefreshCw size={15} />
                            Retry
                          </Button>
                        </div>
                      </div>
                    ) : historyLoading ? (
                      <div className="skeleton-list" role="status">
                        <span className="muted">Loading transactions…</span>
                        <div className="skeleton-row" />
                        <div className="skeleton-row" />
                        <div className="skeleton-row" />
                      </div>
                    ) : (
                      <ActivityList
                        onTopUpDetails={openTopUp}
                        onPayment={openPayment}
                        paymentMeta={paymentMeta}
                        rows={
                          page === "Wallet"
                            ? filteredActivity.slice(0, 5)
                            : filteredActivity
                        }
                        filtered={
                          page === "Activity" && activityFilter !== "ALL"
                        }
                        onTopUp={() => {
                          setError("");
                          setTopUpOpen(true);
                        }}
                        onPayBill={() => navigate("Pay bill")}
                      />
                    )}

                    {page === "Activity" &&
                      (rows.length > 0 || historyPage > 0) && (
                        <div className="pagination">
                          <span className="muted">Page {historyPage + 1}</span>
                          <div className="pagination-controls">
                            <Button
                              disabled={historyPage === 0 || historyLoading}
                              onClick={() => setHistoryPage((i) => i - 1)}
                            >
                              Previous
                            </Button>
                            <Button
                              disabled={rows.length < 10 || historyPage >= 9 || historyLoading}
                              onClick={() => setHistoryPage((i) => i + 1)}
                            >
                              Next
                            </Button>
                          </div>
                        </div>
                      )}
                  </section>
                )}

                {page === "Payment details" && selectedPayment && selectedLiveRefund && <LiveRefundDetails preview={preview} paymentId={selectedPayment} onOriginal={() => openPayment(selectedPayment)} />}
                {page === "Payment details" && selectedPayment && !selectedLiveRefund &&
                  <PaymentDetails key={selectedPayment} id={selectedPayment} preview={preview} onRefund={() => openPayment(selectedPayment, true)} />}
                {page === "Top-up details" && selectedTopUp && <section className="state-card workspace-panels">
                  <h2>Wallet top-up</h2>
                  <dl className="detail-grid">
                    <div><dt>Reference</dt><dd>{selectedTopUp.reference}</dd></div>
                    <div><dt>Status</dt><dd>Completed</dd></div>
                    <div><dt>Amount credited</dt><dd>{money(selectedTopUp.amount)}</dd></div>
                    <div><dt>Date</dt><dd>{date.format(new Date(selectedTopUp.createdAt))}</dd></div>
                  </dl>
                </section>}
                {page === "Notifications" &&
                  <CustomerInbox preview={preview} onPayment={openPayment} onTopUp={id => {
                    void api<Transaction>("/workspace/top-ups/" + id, undefined, undefined, preview)
                      .then(openTopUp).catch(e => toast.error(messageOf(e)));
                  }} onUnread={setUnread} />}
                {page === "Refunds" && <RefundSupportPreview preview={preview} />}
                {page === "Verification requests" && <VerificationSupport />}

                {page === "Pay bill" &&
                  (payment ? (
                    <PaymentStatusCard
                      payment={payment}
                      busy={busy}
                      onRefresh={refreshPaymentStatus}
                      onReset={() => {
                        rememberPayment(null);
                        setFields({});
                        setError("");
                      }}
                      onViewActivity={() => navigate("Activity")}
                      onTopUp={() => {
                        setError("");
                        setTopUpOpen(true);
                      }}
                    />
                  ) : paymentAttempt ? (
                    <section
                      className="state-card compact warning"
                      aria-label="Recover payment submission"
                    >
                      <div className="state-head">
                        <span className="state-icon">
                          <AlertTriangle size={20} />
                        </span>
                        <div className="state-title-wrap">
                          <span className="status-badge">
                            Submission uncertain
                          </span>
                          <h2>Check your submission</h2>
                          <p className="muted">
                            The previous payment attempt did not receive a final
                            response. Retry with the same idempotency key to
                            prevent duplicate charges.
                          </p>
                        </div>
                      </div>
                      <dl className="detail-list">
                        <div>
                          <dt>Idempotency key</dt>
                          <dd className="mono">{paymentAttempt.key}</dd>
                        </div>
                        {paymentAttempt.payload.billAmount && (
                          <div>
                            <dt>Bill amount</dt>
                            <dd>{money(paymentAttempt.payload.billAmount)}</dd>
                          </div>
                        )}
                      </dl>
                      <div className="actions">
                        <Button
                          variant="primary"
                          disabled={busy}
                          onClick={pay}
                        >
                          {busy ? "Checking…" : "Retry payment"}
                        </Button>
                        <Button
                          variant="ghost"
                          disabled={busy}
                          onClick={() => {
                            savePayment(null);
                            toast.info("Cleared pending attempt.");
                          }}
                        >
                          Start over
                        </Button>
                      </div>
                    </section>
                  ) : (
                    <>
                      {catalogError ? (
                        <div className="state-card compact danger" role="alert">
                          <div className="state-head">
                            <span className="state-icon">
                              <AlertCircle size={20} />
                            </span>
                            <div className="state-title-wrap">
                              <h3>Could not load billers</h3>
                              <p className="muted">{catalogError}</p>
                            </div>
                          </div>
                          <div className="actions">
                            <Button
                              variant="primary"
                              onClick={() => {
                                toast.info("Reloading biller catalog…");
                                setCatalogRefresh((n) => n + 1);
                              }}
                            >
                              <RefreshCw size={15} />
                              Retry catalog
                            </Button>
                          </div>
                        </div>
                      ) : catalogLoading && !billers.length ? (
                        <div
                          className="state-card compact"
                          role="status"
                          style={{ marginBottom: 16 }}
                        >
                          <div className="state-head">
                            <span className="state-icon">
                              <Loader2 size={20} className="spin" />
                            </span>
                            <div className="state-title-wrap">
                              <h3>Loading billers…</h3>
                              <p className="muted">
                                Fetching active Egypt utility billers and fee
                                rules.
                              </p>
                            </div>
                          </div>
                        </div>
                      ) : null}

                      <div className="form-card">
                        <form className="form in-card" onSubmit={inquire}>
                          <Label>Biller</Label>
                          <div
                            className="choice-grid"
                            role="group"
                            aria-label="Biller"
                          >
                            {billers.map((biller) => {
                              const selected = biller.id === billerId;
                              return (
                                <button
                                  key={biller.id}
                                  type="button"
                                  className="choice-btn"
                                  aria-pressed={selected}
                                  disabled={busy}
                                  onClick={() => {
                                    setBillerId(biller.id);
                                    setServiceId(
                                      biller.services.length === 1
                                        ? biller.services[0].id
                                        : "",
                                    );
                                    setFields({});
                                    setQuote(null);
                                  }}
                                >
                                  <span className="choice-icon">
                                    <BillerIcon biller={biller} />
                                  </span>
                                  <span className="choice-meta">
                                    <span className="choice-name">
                                      {biller.name}
                                    </span>
                                    <span className="choice-sub">
                                      {biller.services.length === 1
                                        ? biller.services[0].name
                                        : `${biller.services.length} services`}
                                    </span>
                                  </span>
                                </button>
                              );
                            })}
                          </div>

                          {selectedBiller &&
                          selectedBiller.services.length > 1 ? (
                            <>
                              <Label>Service</Label>
                              <div
                                className="choice-grid"
                                role="group"
                                aria-label="Service"
                              >
                                {selectedBiller.services.map((item) => {
                                  const selected = item.id === serviceId;
                                  return (
                                    <button
                                      key={item.id}
                                      type="button"
                                      className="choice-btn"
                                      aria-pressed={selected}
                                      disabled={busy}
                                      onClick={() => {
                                        setServiceId(item.id);
                                        setFields({});
                                        setQuote(null);
                                      }}
                                    >
                                      <span className="choice-icon">
                                        <ServiceIcon name={item.name} />
                                      </span>
                                      <span className="choice-meta">
                                        <span className="choice-name">
                                          {item.name}
                                        </span>
                                      </span>
                                    </button>
                                  );
                                })}
                              </div>
                            </>
                          ) : selectedBiller && service ? (
                            <div className="form-pair">
                              <Label>Service</Label>
                              <div className="service-direct-pill">
                                <ServiceIcon name={service.name} />
                                <span>{service.name}</span>
                              </div>
                            </div>
                          ) : null}
                          {service?.requiredInputFields.map((field) => (
                            <div className="form-pair" key={field.name}>
                              <Label htmlFor={"bill-" + field.name}>
                                {field.label}
                              </Label>
                              <Input
                                id={"bill-" + field.name}
                                required={field.required || (selectedBiller?.code === "TOPUPNET" && field.name === "amount")}
                                inputMode={field.name === "amount" ? "decimal" : undefined}
                                disabled={busy}
                                value={fields[field.name] ?? ""}
                                onChange={(e) => {
                                  setFields({
                                    ...fields,
                                    [field.name]: e.target.value,
                                  });
                                  setQuote(null);
                                }}
                              />
                            </div>
                          ))}
                          <div className="button-row">
                            <Button
                              variant="primary"
                              disabled={busy || !service}
                            >
                              {busy ? "Checking…" : "Check bill"}
                            </Button>
                          </div>
                        </form>
                      </div>

                      {quote && (
                        <section className="quote" aria-label="Bill summary">
                          <h2>Review payment</h2>
                          <dl>
                            {[
                              ["Bill", quote.billAmount],
                              ["Fee", quote.feeAmount],
                              ["Total", quote.totalAmount],
                              [
                                "Daily limit remaining",
                                quote.remainingDailyLimit,
                              ],
                            ].map(([key, value]) => (
                              <div key={key}>
                                <dt>{key}</dt>
                                <dd>{money(value)}</dd>
                              </div>
                            ))}
                          </dl>
                          <div className="actions">
                            <Button
                              variant="primary"
                              disabled={busy}
                              onClick={pay}
                            >
                              {busy ? "Sending…" : "Confirm payment"}
                            </Button>
                            <Button
                              variant="ghost"
                              disabled={busy}
                              onClick={() => setQuote(null)}
                            >
                              Edit details
                            </Button>
                          </div>
                        </section>
                      )}
                    </>
                  ))}

                {page === "Verification" && (
                  <>
                    <div className="tier-grid">
                      <div
                        className={
                          tierLabel === "BASIC"
                            ? "tier-card active"
                            : "tier-card"
                        }
                      >
                        <div className="heading-row">
                          <h3>Basic tier</h3>
                          {tierLabel === "BASIC" && (
                            <span className="status-badge">Current</span>
                          )}
                        </div>
                        <p className="muted">
                          Daily limit: <strong>5,000.00 EGP</strong>
                        </p>
                        <p className="muted">
                          Standard wallet registration with instant utility bill
                          access.
                        </p>
                      </div>
                      <div
                        className={
                          tierLabel === "VERIFIED"
                            ? "tier-card active"
                            : "tier-card"
                        }
                      >
                        <div className="heading-row">
                          <h3>Verified tier</h3>
                          {tierLabel === "VERIFIED" && (
                            <span className="status-badge">Current</span>
                          )}
                        </div>
                        <p className="muted">
                          Daily limit: <strong>30,000.00 EGP</strong>
                        </p>
                        <p className="muted">
                          Higher daily limits unlocked after submitting a valid
                          national ID or passport reference.
                        </p>
                      </div>
                    </div>

                    {tierLabel === "VERIFIED" || verificationStatus?.status === "APPROVED" ? (
                      <section className="state-card compact success">
                        <div className="state-head">
                          <span className="state-icon">
                            <ShieldCheck size={20} />
                          </span>
                          <div className="state-title-wrap">
                            <span className="status-badge">Verified</span>
                            <h2>Your wallet is verified</h2>
                            <p className="muted">
                              Your daily payment limit is <strong>30,000.00 EGP</strong>.
                              {verificationStatus?.documentRef && (
                                <> Approved document reference: <strong>{verificationStatus.documentRef}</strong>.</>
                              )}
                            </p>
                          </div>
                        </div>
                        <div className="actions">
                          <Button variant="primary" onClick={() => navigate("Wallet")}>
                            Back to Wallet
                          </Button>
                          <Button
                            variant="secondary"
                            onClick={() => setVerificationRefresh((n) => n + 1)}
                          >
                            <RefreshCw size={15} />
                            Refresh status
                          </Button>
                        </div>
                      </section>
                    ) : verificationStatus?.status === "PENDING" || verificationSubmitted ? (
                      <section className="state-card compact success">
                        <div className="state-head">
                          <span className="state-icon">
                            <CheckCircle2 size={20} />
                          </span>
                          <div className="state-title-wrap">
                            <span className="status-badge">Pending review</span>
                            <h2>Verification request received</h2>
                            <p className="muted">
                              {verificationStatus?.documentRef ? (
                                <>
                                  Document reference <strong>{verificationStatus.documentRef}</strong> has been submitted and is waiting for review.
                                </>
                              ) : (
                                "Your document reference has been queued for review. Limits update automatically upon approval."
                              )}
                            </p>
                          </div>
                        </div>
                        <div className="actions">
                          <Button
                            variant="primary"
                            onClick={() => setVerificationRefresh((n) => n + 1)}
                          >
                            <RefreshCw size={15} />
                            Refresh status
                          </Button>
                          <Button
                            variant="secondary"
                            onClick={() => navigate("Wallet")}
                          >
                            Back to Wallet
                          </Button>
                        </div>
                      </section>
                    ) : (
                      <div className="form-card">
                        {verificationStatus?.status === "REJECTED" && (
                          <div className="feedback danger" role="alert">
                            <AlertCircle size={18} />
                            <span>
                              Previous request ({verificationStatus.documentRef}) was rejected
                              {verificationStatus.rejectionReason ? `: ${verificationStatus.rejectionReason}` : "."}
                              {" "}You may submit a new document reference.
                            </span>
                          </div>
                        )}
                        <form className="form in-card" onSubmit={verify}>
                          <Label htmlFor="document">Document reference</Label>
                          <Input
                            id="document"
                            name="documentRef"
                            placeholder="e.g. NID-29901011234567"
                            required
                          />
                          <div className="button-row">
                            <Button variant="primary" disabled={busy}>
                              {busy ? "Submitting…" : "Request verification"}
                            </Button>
                            <Button
                              type="button"
                              variant="secondary"
                              onClick={() => setVerificationRefresh((n) => n + 1)}
                            >
                              <RefreshCw size={15} />
                              Refresh status
                            </Button>
                          </div>
                        </form>
                      </div>
                    )}
                  </>
                )}
              </>
            )}
          </div>
        </main>
      </div>

      <Overlay
        open={drawer}
        onOpenChange={setDrawer}
        sheet
        title="PayLink"
        description="Wallet navigation"
      >
        {navList}
        <Button
          onClick={() => {
            setDrawer(false);
            switchMode();
          }}
        >
          {preview ? "Exit preview" : "Preview mode"}
        </Button>
      </Overlay>

      <Overlay
        open={topUpOpen}
        onOpenChange={(open) => {
          if (!busy) {
            setTopUpOpen(open);
            setError("");
          }
        }}
        title="Top up wallet"
        description="Use a demo card to add money in EGP."
      >
        <form className="form" onSubmit={topUp}>
          {error && (
            <div className="feedback danger" role="alert">
              <AlertCircle size={17} />
              <span>{error}</span>
            </div>
          )}
          <Label htmlFor="top-up-amount">Amount (EGP)</Label>
          <Input
            id="top-up-amount"
            inputMode="decimal"
            value={topUpAttempt?.payload.amount ?? amount}
            disabled={!!topUpAttempt || busy}
            onChange={(e) => setAmount(e.target.value)}
            required
          />
          {!topUpAttempt && (
            <div className="preset-row" aria-label="Quick amounts">
              {["100.00", "250.00", "500.00", "1000.00"].map((preset) => (
                <button
                  key={preset}
                  type="button"
                  className="preset-chip"
                  disabled={busy}
                  onClick={() => setAmount(preset)}
                >
                  +{preset} EGP
                </button>
              ))}
            </div>
          )}
          {topUpAttempt && !busy && (
            <p className="muted">
              The previous top-up may have gone through. Retry the same request
              to check.
            </p>
          )}
          <div className="button-row">
            <Button disabled={busy} variant="primary">
              {busy
                ? "Submitting…"
                : topUpAttempt
                  ? "Retry top-up"
                  : "Confirm top-up"}
            </Button>
          </div>
        </form>
      </Overlay>
    </div>
  );
}
