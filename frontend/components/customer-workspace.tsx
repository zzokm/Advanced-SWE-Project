"use client";

import { useEffect, useState } from "react";
import { toast } from "sonner";
import { AlertCircle, Bell, Check, X, Undo2, Clock, ChevronRight, Loader2, RefreshCw } from "lucide-react";
import { api, money, statusLabel } from "../lib/api";
import { Button } from "./ui";
import { LiveRefundPanel, LiveRefundSupport, type RefundView } from "./live-refunds";

type Step = { state: string; at: string };
type Details = {
  paymentId: string; reference: string; biller: string; billAmount: string;
  feeAmount: string; totalAmount: string; status: string; failureReason?: string; billerReference?: string;
  createdAt: string; history: Step[];
};
type Message = {
  id: string; paymentId: string | null; eventName: string; body: string;
  status: string; createdAt: string; readAt: string | null;
};
type Inbox = { items: Message[]; unread: number; hasMore: boolean };
const date = new Intl.DateTimeFormat("en-GB", { dateStyle: "medium", timeStyle: "short", timeZone: "Africa/Cairo" });
export function previewUnread() { return 0; }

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

export function PaymentDetails({ id, preview, onRefund }: { id: string; preview: boolean; onRefund?: () => void }) {
  const [refund, setRefund] = useState<RefundView | null>(null);
  const [data, setData] = useState<Details | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    let active = true;
    const start = setTimeout(() => {
    setLoading(true); setError(""); setData(null);
    api<Details>("/workspace/payments/" + id, undefined, undefined, preview)
      .then(value => { if (active) setData(value); })
      .catch(e => { if (active) setError(e instanceof Error ? e.message : "Please try again."); })
      .finally(() => { if (active) setLoading(false); });
    }, 0);
    return () => { active = false; clearTimeout(start); };
  }, [id, preview, revision]);
  if (loading || error) return <LoadState loading={loading} error={error} retry={() => setRevision(n => n + 1)} />;
  if (!data) return null;
  const history = [...data.history];
  if (refund) {
    history.push({ state: "REFUND_REQUESTED", at: refund.createdAt });
    if (refund.decidedAt) history.push({ state: refund.status === "APPROVED" ? "REFUNDED" : "REFUND_REJECTED", at: refund.decidedAt });
  }
  return <div className="workspace-panels">
    <section className="state-card">
      <div className="section-head"><h2>{data.biller}</h2>
        <div className="actions"><span className="muted">Current status</span><strong className="type-tag">{data.status === "REFUNDED" ? "Failed, funds returned" : statusLabel(data.status)}</strong>
        <Button className="icon-button" aria-label="Refresh payment status" onClick={() => { toast.info("Refreshing payment status…"); setRevision(n => n + 1); }}><RefreshCw size={16} /></Button></div></div>
      <dl className="detail-grid">
        {[
          ["Reference", data.reference], ...(data.billerReference ? [["Biller reference", data.billerReference]] : []), ["Date", date.format(new Date(data.createdAt))],
          ["Bill amount", money(data.billAmount)], ["Fee", money(data.feeAmount)], ["Total", money(data.totalAmount)],
        ].map(([label, value]) => <div key={label}><dt>{label}</dt><dd>{value}</dd></div>)}
      </dl>
      {data.failureReason && <p className="feedback danger">{data.failureReason}</p>}
      {data.status === "UNKNOWN" && <p className="feedback">Funds remain held while the biller confirms the payment.</p>}
    </section>
    <section className="state-card"><h2>Payment history</h2>
      {history.length ? <ol className="timeline">{history.map((step, i) => {
        const tone = step.state === "COMPLETED" ? "complete" : step.state.includes("FAILED") || step.state.includes("REJECTED") ? "failed" : step.state === "REFUNDED" ? "returned" : "pending";
        const Icon = { complete: Check, failed: X, returned: Undo2, pending: Clock }[tone];
        return <li key={i}><span className={`timeline-dot ${tone}`} aria-hidden="true"><Icon size={13} /></span><div><strong>{statusLabel(step.state)}</strong><small>{date.format(new Date(step.at))}</small></div></li>;
      })}</ol>
        : <p className="muted">No state history is available yet.</p>}
    </section>
    {data.status === "COMPLETED" && <LiveRefundPanel paymentId={id} preview={preview} onStatus={setRefund} onRefund={onRefund} />}
  </div>;
}

export function CustomerInbox({ preview, onPayment, onTopUp, onUnread }: {
  preview: boolean; onPayment: (id: string, refund?: boolean) => void; onUnread: (count: number) => void; onTopUp?: (id: string) => void;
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
      setPage(0); setRevision(n => n + 1);
    } catch (e) { toast.error(e instanceof Error ? e.message : "Could not update inbox.", { id: tid }); }
    finally { setSaving(null); }
  }
  return <section className="state-card workspace-panels">
    <div className="section-head"><h2>Messages</h2><Button disabled={!!saving || !(data?.unread || (preview && previewUnread()))} onClick={() => void markAll()}>Mark all as read</Button></div>
    <div className="actions" aria-label="Notification filters">
      {(["unread", "read"] as const).map(value => <Button key={value} aria-pressed={tab === value}
        variant={tab === value ? "primary" : "secondary"} onClick={() => { setTab(value); setPage(0); }}>
        {value === "unread" ? "New" : "Read"}</Button>)}
    </div>
    {loading || error ? <LoadState loading={loading} error={error} retry={() => setRevision(n => n + 1)} /> : !data?.items.length ? <div className="empty-card" role="status"><Bell size={22} /><div><h3>{tab === "unread" ? "No new notifications" : "No read notifications"}</h3><p className="muted">Payment updates will appear here.</p></div></div> :
      <ul className="inbox-list">{(data?.items ?? []).map(item => <li key={item.id}>
        <div><strong>{item.readAt ? "Read" : "Unread"}</strong><p>{item.body}</p><small className="muted">{date.format(new Date(item.createdAt))}</small></div>
        <div className="actions">
          <Button className="subtle-action-button" disabled={!!saving} onClick={() => void changeRead(item)}>{item.readAt ? "Mark unread" : "Mark read"}</Button>
          {item.eventName === "wallet.topup" && onTopUp && <Button className="subtle-action-button" onClick={() => onTopUp(item.id)}>View top-up details <ChevronRight size={15} /></Button>}
          {item.paymentId && <Button className="subtle-action-button" onClick={() => onPayment(item.paymentId!, item.eventName?.startsWith("refund.") ?? false)}>{item.eventName?.startsWith("refund.") ? "View refund" : "View payment"} <ChevronRight size={15} /></Button>}
        </div>
      </li>)}</ul>}
    <div className="pagination"><span>Page {page + 1}</span><div className="actions">
      <Button disabled={!page} onClick={() => setPage(n => n - 1)}>Previous</Button>
      <Button disabled={!data?.hasMore} onClick={() => setPage(n => n + 1)}>Next</Button>
    </div></div>
  </section>;
}

export function RefundSupportPreview({ preview = true }: { preview?: boolean }) {
  return <LiveRefundSupport preview={preview} />;
}
