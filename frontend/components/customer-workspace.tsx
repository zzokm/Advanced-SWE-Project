"use client";

import { useEffect, useState } from "react";
import { toast } from "sonner";
import { AlertCircle, Bell, CheckCircle2, ChevronRight, Loader2, RefreshCw } from "lucide-react";
import { api, money } from "../lib/api";
import { Button } from "./ui";
import { LiveRefundPanel, LiveRefundSupport } from "./live-refunds";

type Step = { state: string; at: string };
type Details = {
  paymentId: string; reference: string; biller: string; billAmount: string;
  feeAmount: string; totalAmount: string; status: string; failureReason?: string;
  createdAt: string; history: Step[];
};
type Message = {
  id: string; paymentId: string | null; eventName: string; body: string;
  status: string; createdAt: string; readAt: string | null;
};
type Inbox = { items: Message[]; unread: number; hasMore: boolean };
export type Refund = { paymentId: string; reference: string; refundReference: string; createdAt: string; status: "REQUESTED" | "APPROVED" | "REJECTED"; amount: string };
const date = new Intl.DateTimeFormat("en-GB", { dateStyle: "medium", timeStyle: "short", timeZone: "Africa/Cairo" });
const refundKey = "paylink-preview-refunds";
export function refunds(): Refund[] {
  try {
    const items = JSON.parse(sessionStorage.getItem(refundKey) ?? "[]") as Refund[];
    return items.map(r => ({ ...r, refundReference: r.refundReference || "REF-" + r.paymentId,
      createdAt: r.createdAt || "2026-01-01T00:00:00Z" }));
  }
  catch { return []; }
}
function readRefundNotices(): string[] {
  try { return JSON.parse(sessionStorage.getItem("paylink-preview-refund-read") ?? "[]") as string[]; }
  catch { return []; }
}
export function previewUnread() {
  const read = readRefundNotices();
  return refunds().filter(r => r.status === "APPROVED" && !read.includes(r.refundReference)).length;
}
function saveRefunds(items: Refund[]) { sessionStorage.setItem(refundKey, JSON.stringify(items)); }

function LoadState({ loading, error, retry }: { loading: boolean; error: string; retry: () => void }) {
  return loading ? (
    <div className="state-card" role="status"><Loader2 className="spin" size={20} /> Loading…</div>
  ) : (
    <div className="state-card danger" role="alert">
      <div className="state-head"><AlertCircle size={20} /><div><h3>Could not load this view</h3><p className="muted">{error}</p></div></div>
      <Button className="subtle-action-button" onClick={retry}><RefreshCw size={15} /> Retry</Button>
    </div>
  );
}

export function PaymentDetails({ id, preview }: { id: string; preview: boolean }) {
  const [data, setData] = useState<Details | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [revision, setRevision] = useState(0);
  const [refund, setRefund] = useState<Refund | null>(null);
  useEffect(() => {
    let active = true;
    const start = setTimeout(() => {
    setLoading(true); setError(""); setData(null);
    api<Details>("/workspace/payments/" + id, undefined, undefined, preview)
      .then(value => { if (active) setData(value); })
      .catch(e => { if (active) setError(e instanceof Error ? e.message : "Please try again."); })
      .finally(() => { if (active) setLoading(false); });
    setRefund(preview ? refunds().find(r => r.paymentId === id) ?? null : null);
    }, 0);
    return () => { active = false; clearTimeout(start); };
  }, [id, preview, revision]);
  if (loading || error) return <LoadState loading={loading} error={error} retry={() => setRevision(n => n + 1)} />;
  if (!data) return null;
  function requestPreview() {
    if (!data || !preview || data.status !== "COMPLETED") return;
    const all = refunds();
    const existing = all.find(r => r.paymentId === id);
    if (existing) { setRefund(existing); return; }
    const next: Refund = { paymentId: id, reference: data.reference, refundReference: "REF-" + crypto.randomUUID(),
      createdAt: new Date().toISOString(), amount: data.totalAmount, status: "REQUESTED" };
    saveRefunds([...all, next]); setRefund(next);
    toast.success("Preview refund requested.");
  }
  return <div className="workspace-panels">
    <section className="state-card">
      <div className="section-head"><h2>{data.biller}</h2>
        <div className="actions"><span className="muted">Current status</span><strong className="type-tag">{data.status.replaceAll("_", " ")}</strong>
        <Button className="icon-button" aria-label="Refresh payment status" onClick={() => { toast.info("Refreshing payment status…"); setRevision(n => n + 1); }}><RefreshCw size={16} /></Button></div></div>
      <dl className="detail-grid">
        {[
          ["Reference", data.reference], ["Date", date.format(new Date(data.createdAt))],
          ["Bill amount", money(data.billAmount)], ["Fee", money(data.feeAmount)], ["Total", money(data.totalAmount)],
        ].map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}
      </dl>
      {data.failureReason && <p className="feedback danger">{data.failureReason}</p>}
      {data.status === "UNKNOWN" && <p className="feedback">Funds remain held while the biller confirms the payment.</p>}
    </section>
    <section className="state-card"><h2>Payment history</h2>
      {data.history.length ? <ol className="timeline">{data.history.map((step, i) =>
        <li key={i}><span className="timeline-dot" aria-hidden="true" /><div><strong>{step.state.replaceAll("_", " ")}</strong><small>{date.format(new Date(step.at))}</small></div></li>)}</ol>
        : <p className="muted">No state history is available yet.</p>}
      {refund?.status === "APPROVED" && <p className="feedback">Preview refund {refund.refundReference} approved for {money(refund.amount)}.</p>}
    </section>
    {data.status === "COMPLETED" && !preview && <LiveRefundPanel paymentId={id} />}
    {data.status === "COMPLETED" && preview && <section className="state-card">
      <h2>Refund request</h2>
      <p className="muted">{refund ? "Preview status: " + refund.status :
        preview ? "Preview only. No money moves when you request a sample refund." :
        "Refund requests will become available when the payment and wallet refund services are ready."}</p>
      <Button className="subtle-action-button" disabled={!preview || !!refund} onClick={requestPreview}>
        {refund ? "Request recorded" : preview ? "Request preview refund" : "Request refund"}
      </Button>
    </section>}
  </div>;
}

export function CustomerInbox({ preview, onPayment, onUnread }: {
  preview: boolean; onPayment: (id: string, refund?: boolean) => void; onUnread: (count: number) => void;
}) {
  const [data, setData] = useState<Inbox | null>(null);
  const [page, setPage] = useState(0);
  const [tab, setTab] = useState<"unread" | "read">("unread");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [revision, setRevision] = useState(0);
  const [saving, setSaving] = useState<string | null>(null);
  useEffect(() => {
    let active = true;
    const start = setTimeout(() => {
    setLoading(true); setError("");
    api<Inbox>("/workspace/inbox?page=" + page + "&tab=" + tab, undefined, undefined, preview)
      .then(value => { if (active) { setData(value); onUnread(value.unread + (preview ? previewUnread() : 0)); } })
      .catch(e => { if (active) setError(e instanceof Error ? e.message : "Please try again."); })
      .finally(() => { if (active) setLoading(false); });
    }, 0);
    return () => { active = false; clearTimeout(start); };
  }, [page, tab, preview, revision, onUnread]);
  async function changeRead(item: Message) {
    if (saving) return;
    setSaving(item.id);
    const tid = toast.loading(item.readAt ? "Marking unread…" : "Marking read…");
    try {
      await api("/workspace/inbox/" + item.id + "/read", { read: !item.readAt }, undefined, preview);
      toast.success("Inbox updated.", { id: tid }); setRevision(n => n + 1);
    } catch (e) { toast.error(e instanceof Error ? e.message : "Could not update message.", { id: tid }); }
    finally { setSaving(null); }
  }
  async function markAll() {
    if (saving) return;
    setSaving("all");
    const tid = toast.loading("Marking all as read…");
    try {
      await api("/workspace/inbox/read-all", {}, undefined, preview);
      toast.success("All notifications marked read.", { id: tid });
      if (preview) sessionStorage.setItem("paylink-preview-refund-read", JSON.stringify(
        refunds().filter(r => r.status === "APPROVED").map(r => r.refundReference)));
      setPage(0); setRevision(n => n + 1);
    } catch (e) { toast.error(e instanceof Error ? e.message : "Could not update inbox.", { id: tid }); }
    finally { setSaving(null); }
  }
  const localNotices = preview && page === 0 ? refunds().filter(r => r.status === "APPROVED" &&
    (tab === "read") === readRefundNotices().includes(r.refundReference)) : [];
  function toggleLocal(ref: string) {
    const read = readRefundNotices();
    sessionStorage.setItem("paylink-preview-refund-read", JSON.stringify(
      read.includes(ref) ? read.filter(x => x !== ref) : [...read, ref]));
    setRevision(n => n + 1);
  }
  return <section className="state-card workspace-panels">
    <div className="section-head"><h2>Messages</h2><Button disabled={!!saving || !(data?.unread || (preview && previewUnread()))} onClick={() => void markAll()}>Mark all as read</Button></div>
    <div className="actions" aria-label="Notification filters">
      {(["unread", "read"] as const).map(value => <Button key={value} aria-pressed={tab === value}
        variant={tab === value ? "primary" : "secondary"} onClick={() => { setTab(value); setPage(0); }}>
        {value === "unread" ? "New" : "Read"}</Button>)}
    </div>
    {loading || error ? <LoadState loading={loading} error={error} retry={() => setRevision(n => n + 1)} /> : !data?.items.length && !localNotices.length ? <div className="empty-card" role="status"><Bell size={22} /><div><h3>{tab === "unread" ? "No new notifications" : "No read notifications"}</h3><p className="muted">Payment updates will appear here.</p></div></div> :
      <ul className="inbox-list">{localNotices.map(r => <li key={r.refundReference}>
        <div><strong>Refund approved</strong><p>Refund {r.refundReference} for payment {r.reference} was approved.</p></div>
        <div className="actions"><Button onClick={() => toggleLocal(r.refundReference)}>{tab === "read" ? "Mark unread" : "Mark read"}</Button>
        <Button onClick={() => onPayment(r.refundReference)}>View refund</Button></div>
      </li>)}{(data?.items ?? []).map(item => <li key={item.id}>
        <div><strong>{item.readAt ? "Read" : "Unread"}</strong><p>{item.body}</p><small className="muted">{date.format(new Date(item.createdAt))}</small></div>
        <div className="actions">
          <Button className="subtle-action-button" disabled={!!saving} onClick={() => void changeRead(item)}>{item.readAt ? "Mark unread" : "Mark read"}</Button>
          {item.paymentId && <Button className="subtle-action-button" onClick={() => onPayment(item.paymentId!, item.eventName?.startsWith("refund.") ?? false)}>{item.eventName?.startsWith("refund.") ? "View refund" : "View payment"} <ChevronRight size={15} /></Button>}
        </div>
      </li>)}</ul>}
    <div className="pagination"><span>Page {page + 1}</span><div className="actions">
      <Button disabled={!page} onClick={() => setPage(n => n - 1)}>Previous</Button>
      <Button disabled={!data?.hasMore} onClick={() => setPage(n => n + 1)}>Next</Button>
    </div></div>
  </section>;
}

/** Synthetic support workflow. No live approval or wallet mutation is available here. */
export function RefundSupportPreview({ preview = true }: { preview?: boolean }) {
  const [items, setItems] = useState<Refund[]>([]);
  useEffect(() => {
    const start = setTimeout(() => setItems(refunds()), 0);
    return () => clearTimeout(start);
  }, []);
  function decide(id: string, status: "APPROVED" | "REJECTED") {
    const next = refunds().map(r => r.paymentId === id && r.status === "REQUESTED" ? { ...r, status } : r);
    saveRefunds(next); setItems(next); toast.success("Preview decision recorded locally.");
  }
  if (!preview) return <LiveRefundSupport />;
  return <section className="state-card workspace-panels">
    <h2>Refunds</h2>
    <p className="muted">Synthetic session data only. Decisions here do not move money.</p>
    {!items.length && <p role="status">Request a preview refund from a completed payment to see it here.</p>}
    {items.map(item => <div className="inbox-row" key={item.paymentId}>
      <strong>{item.refundReference}</strong><span>{money(item.amount)} · {item.status}</span>
      {item.status === "REQUESTED" && <div className="actions">
        <Button onClick={() => decide(item.paymentId, "APPROVED")}><CheckCircle2 size={16} /> Preview approve</Button>
        <Button onClick={() => decide(item.paymentId, "REJECTED")}>Preview reject</Button>
      </div>}
    </div>)}
  </section>;
}

export function PreviewRefundDetails({ refund }: { refund: Refund }) {
  return <section className="state-card workspace-panels">
    <h2>Refund details</h2>
    <dl className="detail-grid">
      {[["Refund reference", refund.refundReference], ["Original payment", refund.reference],
        ["Amount", money(refund.amount)], ["Status", refund.status],
        ["Date", date.format(new Date(refund.createdAt))]].map(([label, value]) =>
        <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}
    </dl>
    <p className="muted">Synthetic preview transaction.</p>
  </section>;
}
