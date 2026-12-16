"use client";
import { useEffect, useState, useRef, type FormEvent } from "react";
import { useTheme } from "next-themes";
import {
  ArrowDownLeft,
  ArrowUpRight,
  Banknote,
  ChevronRight,
  History,
  Menu,
  Moon,
  PanelLeftClose,
  PanelLeftOpen,
  Plus,
  Receipt,
  ShieldCheck,
  Sun,
  Wallet,
} from "lucide-react";
import {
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

type Page = "Wallet" | "Pay bill" | "Activity" | "Verification";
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
] as const;
const example: Balance = { available: "2480.00", held: "125.00" };
const samples: Transaction[] = [
  {
    id: "one",
    type: "PAYMENT",
    direction: "DEBIT",
    amount: "350.00",
    paymentId: null,
    reason: "ElectroCo electricity",
    createdAt: "2026-12-16T12:00:00+02:00",
  },
  {
    id: "two",
    type: "TOP_UP",
    direction: "CREDIT",
    amount: "500.00",
    paymentId: null,
    reason: "Card top-up",
    createdAt: "2026-12-16T10:00:00+02:00",
  },
  {
    id: "three",
    type: "PAYMENT",
    direction: "DEBIT",
    amount: "240.00",
    paymentId: null,
    reason: "AquaCo water",
    createdAt: "2026-12-14T10:00:00+02:00",
  },
];
const read = <T,>(key: string): T | null => {
  try {
    return JSON.parse(sessionStorage.getItem(key) ?? "null") as T | null;
  } catch {
    return null;
  }
};
const messageOf = (error: unknown) =>
  error instanceof Error ? error.message : "Please try again.";
const date = new Intl.DateTimeFormat("en-GB", {
  dateStyle: "medium",
  timeZone: "Africa/Cairo",
});
function ActivityList({ rows }: { rows: Transaction[] }) {
  if (!rows.length)
    return (
      <div className="empty">
        <History size={22} />
        <strong>No transactions yet</strong>
        <p>Wallet activity will appear here after your first transaction.</p>
      </div>
    );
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
          return (
            <tr key={row.id}>
              <td>
                <div className="entry">
                  <span className="glyph">
                    <Icon size={16} />
                  </span>
                  <div>
                    <strong>
                      {row.reason ||
                        row.type.toLowerCase().replaceAll("_", " ")}
                    </strong>
                    <small>{date.format(new Date(row.createdAt))}</small>
                  </div>
                </div>
              </td>
              <td>{date.format(new Date(row.createdAt))}</td>
              <td>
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
export function WalletApp() {
  const [ready, setReady] = useState(false),
    [customer, setCustomer] = useState<Customer | null>(null),
    [page, setPage] = useState<Page>("Wallet");
  const [collapsed, setCollapsed] = useState(false),
    [drawer, setDrawer] = useState(false),
    [preview, setPreview] = useState(false);
  const [balance, setBalance] = useState<Balance | null>(null),
    [rows, setRows] = useState<Transaction[]>([]),
    [historyPage, setHistoryPage] = useState(0),
    [historyLoading, setHistoryLoading] = useState(false),
    [historyError, setHistoryError] = useState("");
  const [revision, setRevision] = useState(0),
    [topUpOpen, setTopUpOpen] = useState(false),
    [amount, setAmount] = useState("");
  const [busy, setBusy] = useState(false),
    [error, setError] = useState(""),
    [notice, setNotice] = useState("");
  const [billers, setBillers] = useState<Biller[]>([]),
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
  const [scenario, setScenario] = useState("Pending");
  const lock = useRef(false),
    pane = useRef<HTMLElement>(null);
  const service = billers
    .find((item) => item.id === billerId)
    ?.services.find((item) => item.id === serviceId);
  const selectedBiller = billers.find((item) => item.id === billerId);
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
        if (pending || result) setPage("Pay bill");
      }
      setCollapsed(read<boolean>("paylink-collapsed") ?? false);
      setReady(true);
    }, 0);
    return () => clearTimeout(hydrate);
  }, []);
  useEffect(() => {
    if (!customer || preview) return;
    let active = true;
    const start = setTimeout(() => {
      setHistoryLoading(true);
      setHistoryError("");
      Promise.all([
        api<Balance>(`/wallets/${customer.walletId}/balance`),
        api<Transaction[]>(
          `/wallets/${customer.walletId}/transactions?page=${historyPage}&size=10`,
        ),
      ])
        .then(([nextBalance, activity]) => {
          if (active) {
            setBalance(nextBalance);
            setRows(activity);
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
  }, [customer, preview, historyPage, revision]);
  useEffect(() => {
    if (page !== "Pay bill" || preview || !customer) return;
    let active = true;
    api<Biller[]>("/billers")
      .then((items) => {
        if (active) {
          setCatalogError("");
          setBillers(items.filter((biller) => biller.active));
        }
      })
      .catch((e) => {
        if (active) setCatalogError(messageOf(e));
      });
    return () => {
      active = false;
    };
  }, [page, preview, customer, catalogRefresh]);
  function navigate(next: Page) {
    if (lock.current) return;
    setPage(next);
    setDrawer(false);
    setError("");
    setNotice("");
    if (next === "Wallet") setHistoryPage(0);
    pane.current?.scrollTo({ top: 0 });
  }
  function toggleSidebar() {
    const value = !collapsed;
    setCollapsed(value);
    sessionStorage.setItem("paylink-collapsed", JSON.stringify(value));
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
      const account = await api<Customer>("/customers", {
        name: data.get("name"),
        phone: data.get("phone"),
        email: data.get("email") || null,
      });
      sessionStorage.setItem("paylink-wallet", JSON.stringify(account));
      setCustomer(account);
    });
  }
  function saveTopUp(attempt: Attempt<TopUp> | null) {
    setTopUpAttempt(attempt);
    const key = "paylink-topup:" + customer!.walletId;
    if (attempt) sessionStorage.setItem(key, JSON.stringify(attempt));
    else sessionStorage.removeItem(key);
  }
  function topUp(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!customer) return;
    const normalized = decimal(amount);
    if (!topUpAttempt && !normalized) {
      setError(
        "Enter an amount greater than zero with up to two decimal places.",
      );
      return;
    }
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
      try {
        const next = await api<Balance>(
          `/wallets/${customer.walletId}/top-ups`,
          attempt.payload,
        );
        saveTopUp(null);
        setBalance(next);
        setAmount("");
        setTopUpOpen(false);
        setHistoryPage(0);
        setRevision((n) => n + 1);
        setNotice("Top-up complete.");
      } catch (e) {
        if (!uncertain(e)) saveTopUp(null);
        throw e;
      }
    });
  }
  function inquire(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!customer) return;
    void run(async () => {
      setQuote(null);
      setQuote(
        await api<Inquiry>("/payments/inquiry", {
          customerId: customer.customerId,
          billerId,
          serviceId,
          customerInput: fields,
        }),
      );
    });
  }
  function savePayment(attempt: Attempt<Pay> | null) {
    setPaymentAttempt(attempt);
    const key = "paylink-pay:" + customer!.walletId;
    if (attempt) sessionStorage.setItem(key, JSON.stringify(attempt));
    else sessionStorage.removeItem(key);
  }
  function rememberPayment(result: Payment | null) {
    setPayment(result);
    const key = "paylink-result:" + customer!.walletId;
    if (result) sessionStorage.setItem(key, JSON.stringify(result));
    else sessionStorage.removeItem(key);
  }
  function pay() {
    if (!customer || (!quote && !paymentAttempt)) return;
    void run(async () => {
      const attempt = beginAttempt(paymentAttempt, {
        customerId: customer.customerId,
        walletId: customer.walletId,
        billerId,
        serviceId,
        billAmount: quote?.billAmount ?? "",
        customerInput: fields,
      });
      savePayment(attempt);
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
      } catch (e) {
        if (!uncertain(e)) savePayment(null);
        throw e;
      }
    });
  }
  function verify(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!customer) return;
    const documentRef = new FormData(event.currentTarget).get("documentRef");
    void run(async () => {
      await api(`/customers/${customer.customerId}/verification-requests`, {
        documentRef,
      });
      setNotice("Verification request submitted.");
    });
  }
  function switchMode() {
    if (lock.current) return;
    setPreview(!preview);
    navigate("Wallet");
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
          onClick={() => navigate(label)}
        >
          <Icon size={19} />
          <span>{label}</span>
        </Button>
      ))}
    </nav>
  );
  const displaying = preview ? example : balance;
  const activity = preview ? samples : rows;
  return (
    <div className={collapsed ? "shell collapsed" : "shell"}>
      <aside className="sidebar">
        <div className="wordmark">PayLink</div>
        {navList}
        <div className="sidebar-bottom">
          <Button
            variant="ghost"
            onClick={switchMode}
            aria-label={preview ? "Exit preview" : "Enter preview"}
          >
            <Banknote size={19} />
            <span>{preview ? "Exit preview" : "Preview mode"}</span>
          </Button>
          <Button
            variant="ghost"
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
          <Button
            className="mobile-menu icon-button"
            variant="ghost"
            aria-label="Open navigation"
            onClick={() => setDrawer(true)}
          >
            <Menu size={22} />
          </Button>
          <div className="breadcrumbs" aria-label="Breadcrumb">
            <span>PayLink</span>
            <ChevronRight size={14} />
            <strong>{page}</strong>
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
            {preview && (
              <div role="status" className="preview-banner">
                <strong>Preview mode</strong>
                <span>Sample data</span>
                <Button onClick={switchMode}>Return to live wallet</Button>
              </div>
            )}
            <div className="heading">
              <h1>
                {page === "Wallet" && ready && !customer && !preview
                  ? "Open your wallet"
                  : page}
              </h1>
              <p>
                {page === "Wallet"
                  ? "Check your balance and manage your money."
                  : page === "Pay bill"
                    ? "Check your bill before paying from your wallet."
                    : page === "Activity"
                      ? "Review movements in your wallet."
                      : "Request a wallet verification upgrade."}
              </p>
            </div>
            {error && !topUpOpen && (
              <p className="feedback" role="alert">
                {error}
              </p>
            )}
            {notice && (
              <p className="feedback" role="status">
                {notice}
              </p>
            )}
            {!ready ? (
              <p role="status">Loading wallet…</p>
            ) : !customer && !preview ? (
              <form className="form" onSubmit={register}>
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
                <Button variant="primary" disabled={busy}>
                  {busy ? "Creating wallet…" : "Create wallet"}
                </Button>
                <Button type="button" variant="ghost" onClick={switchMode}>
                  Explore a sample wallet
                </Button>
              </form>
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
                        disabled={preview}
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
                      {page === "Wallet" && (
                        <Button
                          variant="ghost"
                          onClick={() => navigate("Activity")}
                        >
                          View all <ChevronRight size={16} />
                        </Button>
                      )}
                    </div>
                    {!preview && historyError ? (
                      <p role="alert">
                        {historyError}{" "}
                        <Button onClick={() => setRevision((n) => n + 1)}>
                          Retry
                        </Button>
                      </p>
                    ) : !preview && historyLoading ? (
                      <p role="status">Loading transactions…</p>
                    ) : (
                      <ActivityList
                        rows={
                          page === "Wallet" ? activity.slice(0, 5) : activity
                        }
                      />
                    )}
                    {page === "Activity" && !preview && (
                      <div className="pagination">
                        <Button
                          disabled={historyPage === 0 || historyLoading}
                          onClick={() => setHistoryPage((i) => i - 1)}
                        >
                          Previous
                        </Button>
                        <span>Page {historyPage + 1}</span>
                        <Button
                          disabled={rows.length < 10 || historyLoading}
                          onClick={() => setHistoryPage((i) => i + 1)}
                        >
                          Next
                        </Button>
                      </div>
                    )}
                  </section>
                )}
                {page === "Pay bill" &&
                  (preview ? (
                    <section className="form">
                      <Label htmlFor="scenario">TopUpNet outcome</Label>
                      <select
                        className="field"
                        id="scenario"
                        value={scenario}
                        onChange={(e) => setScenario(e.target.value)}
                      >
                        {["Pending", "Completed", "Failed"].map((state) => (
                          <option key={state}>{state}</option>
                        ))}
                      </select>
                      <div className="feedback" role="status">
                        {scenario === "Pending"
                          ? "Pending confirmation. Funds remain held."
                          : scenario === "Completed"
                            ? "Payment completed."
                            : "The biller declined the payment."}
                      </div>
                      <h2>Refund request</h2>
                      <Label htmlFor="refund">Reason</Label>
                      <Input id="refund" placeholder="Enter a sample reason" />
                      <p className="muted">
                        Refund submission is unavailable. Sample status:
                        Awaiting review.
                      </p>
                      <Button disabled>Request refund</Button>
                    </section>
                  ) : payment ? (
                    <section className="form">
                      <h2>{statusLabel(payment.status)}</h2>
                      <p>
                        Reference <strong>{payment.reference}</strong>
                      </p>
                      <p>
                        Total <strong>{money(payment.totalAmount)}</strong>
                      </p>
                      <p role="status">
                        {payment.status === "UNKNOWN"
                          ? "The biller has yet to confirm the payment. Funds remain held."
                          : (payment.failureReason ?? payment.message)}
                      </p>
                      <Button
                        disabled={busy}
                        onClick={() =>
                          void run(async () => {
                            rememberPayment(
                              await api<Payment>(
                                "/payments/" + payment.paymentId,
                              ),
                            );
                            setRevision((n) => n + 1);
                          })
                        }
                      >
                        Refresh status
                      </Button>
                      <Button
                        disabled={busy}
                        variant="ghost"
                        onClick={() => {
                          rememberPayment(null);
                          setFields({});
                          setError("");
                        }}
                      >
                        Pay another bill
                      </Button>
                    </section>
                  ) : paymentAttempt ? (
                    <section className="form">
                      <h2>Check your submission</h2>
                      <p>Retry the same payment to recover its result.</p>
                      <Button variant="primary" disabled={busy} onClick={pay}>
                        {busy ? "Checking…" : "Retry payment"}
                      </Button>
                    </section>
                  ) : (
                    <>
                      {catalogError && (
                        <p role="alert">
                          {catalogError}{" "}
                          <Button
                            onClick={() => setCatalogRefresh((n) => n + 1)}
                          >
                            Retry catalog
                          </Button>
                        </p>
                      )}
                      {!billers.length && !catalogError && (
                        <p role="status">Loading billers…</p>
                      )}
                      <form className="form" onSubmit={inquire}>
                        <Label htmlFor="biller">Biller</Label>
                        <select
                          id="biller"
                          className="field"
                          value={billerId}
                          required
                          disabled={busy}
                          onChange={(e) => {
                            setBillerId(e.target.value);
                            setServiceId("");
                            setFields({});
                            setQuote(null);
                          }}
                        >
                          <option value="">Choose a biller</option>
                          {billers.map((biller) => (
                            <option key={biller.id} value={biller.id}>
                              {biller.name}
                            </option>
                          ))}
                        </select>
                        <Label htmlFor="service">Service</Label>
                        <select
                          id="service"
                          className="field"
                          value={serviceId}
                          required
                          disabled={busy || !selectedBiller}
                          onChange={(e) => {
                            setServiceId(e.target.value);
                            setFields({});
                            setQuote(null);
                          }}
                        >
                          <option value="">Choose a service</option>
                          {selectedBiller?.services.map((item) => (
                            <option key={item.id} value={item.id}>
                              {item.name}
                            </option>
                          ))}
                        </select>
                        {service?.requiredInputFields.map((field) => (
                          <div className="form-pair" key={field.name}>
                            <Label htmlFor={"bill-" + field.name}>
                              {field.label}
                            </Label>
                            <Input
                              id={"bill-" + field.name}
                              required={field.required}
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
                        <Button variant="primary" disabled={busy || !service}>
                          {busy ? "Working…" : "Check bill"}
                        </Button>
                      </form>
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
                          <Button
                            variant="primary"
                            disabled={busy}
                            onClick={pay}
                          >
                            Confirm payment
                          </Button>
                        </section>
                      )}
                    </>
                  ))}
                {page === "Verification" &&
                  (preview ? (
                    <p>
                      Verification submission is available in the live wallet.
                    </p>
                  ) : (
                    <form className="form" onSubmit={verify}>
                      <Label htmlFor="document">Document reference</Label>
                      <Input id="document" name="documentRef" required />
                      <Button variant="primary" disabled={busy}>
                        Request verification
                      </Button>
                    </form>
                  ))}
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
          {error && <p role="alert">{error}</p>}
          <Label htmlFor="top-up-amount">Amount (EGP)</Label>
          <Input
            id="top-up-amount"
            inputMode="decimal"
            value={topUpAttempt?.payload.amount ?? amount}
            disabled={!!topUpAttempt || busy}
            onChange={(e) => setAmount(e.target.value)}
            required
          />
          {topUpAttempt && !busy && (
            <p>
              The previous top-up may have gone through. Retry the same request
              to check.
            </p>
          )}
          <Button disabled={busy} variant="primary">
            {busy
              ? "Submitting…"
              : topUpAttempt
                ? "Retry top-up"
                : "Confirm top-up"}
          </Button>
        </form>
      </Overlay>
    </div>
  );
}
