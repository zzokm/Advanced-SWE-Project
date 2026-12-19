"use client";
import { useEffect, useState } from "react";
import { toast } from "sonner";
import { api, decode, money } from "../lib/api";
import { Button, Input } from "./ui";

export type RefundView = { id: string; paymentId: string; paymentReference: string; reference: string; amount: string; status: string;
  reason: string; createdAt: string; decidedAt?: string; decisionReason?: string };
type Status = { refund: RefundView | null };
type Page = { items: RefundView[]; hasMore: boolean };

export function LiveRefundPanel({ paymentId, preview = false, onStatus }: { paymentId: string; preview?: boolean; onStatus?: (refund: RefundView | null) => void }) {
  const [refund, setRefund] = useState<RefundView | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [reason, setReason] = useState("");
  const [busy, setBusy] = useState(false);
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    let active = true;
    const timer = setTimeout(() => {
      setLoading(true); setError("");
      api<Status>("/workspace/refunds/" + paymentId, undefined, undefined, preview)
        .then(r => { if (active) setRefund(r.refund); })
        .catch(e => { if (active) setError(e.message); })
        .finally(() => { if (active) setLoading(false); });
    }, 0);
    return () => { active = false; clearTimeout(timer); };
  }, [paymentId, revision, preview]);
  useEffect(() => { onStatus?.(refund); }, [refund, onStatus]);
  async function submit() {
    if (busy || !reason.trim()) return;
    setBusy(true);
    const id = toast.loading("Requesting refund…");
    try {
      const result = await api<RefundView>("/workspace/refunds/" + paymentId, { reason: reason.trim() }, undefined, preview);
      setRefund(result); toast.success("Refund requested.", { id });
    } catch (e) {
      toast.error(e instanceof Error ? e.message : "Refund request failed.", { id });
      setRevision(n => n + 1);
    } finally { setBusy(false); }
  }
  return <section className="state-card workspace-panels">
    <div className="section-head"><h2>Refund request</h2>
      <Button aria-label="Refresh refund status" onClick={() => setRevision(n => n + 1)}><RefreshLabel /></Button></div>
    {loading ? <p role="status">Loading refund status…</p> : error ? <p role="alert">{error} <Button onClick={() => setRevision(n => n + 1)}>Retry</Button></p>
      : refund ? <>
        <dl className="detail-grid">
          <div><dt>Refund request reference</dt><dd>{refund.reference}</dd></div>
          <div><dt>Status</dt><dd>{refund.status}</dd></div>
          <div><dt>Amount</dt><dd>{money(refund.amount)}</dd></div>
          <div><dt>Original payment reference</dt><dd>{refund.paymentReference}</dd></div>
          <div><dt>Request reason</dt><dd>{refund.reason}</dd></div>
          {refund.decisionReason && <div><dt>{refund.status === "APPROVED" ? "Approval reason" : "Rejection reason"}</dt><dd>{refund.decisionReason}</dd></div>}
          {refund.status === "APPROVED" && <div><dt>Refund transaction reference</dt><dd>{refund.reference}</dd></div>}
        </dl>
        {refund.status === "APPROVED" && <p className="feedback">Refund credited to your wallet as a separate transaction. Original payment: {refund.paymentReference}.</p>}
        {refund.decidedAt && <p className="muted">Decision recorded {new Date(refund.decidedAt).toLocaleString()}.</p>}</>
      : <form className="workspace-panels" onSubmit={e => { e.preventDefault(); void submit(); }}>
        <label htmlFor="refund-reason">Reason for full refund</label>
        <Input id="refund-reason" value={reason} maxLength={500} required onChange={e => setReason(e.target.value)} />
        <Button type="submit" disabled={busy || !reason.trim()}>{busy ? "Requesting…" : "Request refund"}</Button>
      </form>}
  </section>;
}
function RefreshLabel() { return <>Refresh</>; }

async function supportApi<T>(path: string, token: string, actor: string, reason?: string): Promise<T> {
  const response = await fetch("/api/v1/support/refunds" + path, {
    method: reason === undefined ? "GET" : "POST", cache: "no-store",
    headers: { "Content-Type": "application/json", "X-Support-Token": token, "X-Actor-Id": actor },
    body: reason === undefined ? undefined : JSON.stringify({ reason }),
  });
  if (!response.ok) throw new Error(response.status === 403 ? "Support access is unavailable or invalid." : "Support request failed.");
  return decode<T>(await response.text());
}

export function LiveRefundSupport({ preview = false }: { preview?: boolean }) {
  const [actor, setActor] = useState("");
  const [token, setToken] = useState("");
  const [access, setAccess] = useState<{ actor: string; token: string } | null>(null);
  const [items, setItems] = useState<RefundView[]>([]);
  const [page, setPage] = useState(0);
  const [more, setMore] = useState(false);
  const [reason, setReason] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  useEffect(() => {
    if (!access && !preview) return;
    let active = true;
    (preview ? api<Page>("/workspace/preview-refunds?page=" + page, undefined, undefined, true) : supportApi<Page>("?page=" + page, access!.token, access!.actor))
      .then(r => { if (active) { setItems(r.items); setMore(r.hasMore); setError(""); } })
      .catch(e => { if (active) setError(e.message); });
    return () => { active = false; };
  }, [access, page, preview]);
  async function decide(id: string, action: "approve" | "reject") {
    if ((!access && !preview) || !reason.trim() || busy) return;
    setBusy(true);
    const tid = toast.loading("Recording decision…");
    try {
      if (preview) {
        const updated = await api<RefundView>("/workspace/preview-refunds/" + id + "/" + action, { reason: reason.trim() }, undefined, true);
        setItems(old => old.map(r => r.id === id ? updated : r));
      } else {
        await supportApi("/" + id + "/" + action, access!.token, access!.actor, reason.trim());
        setItems(old => old.filter(r => r.id !== id));
      }
      setReason("");
      toast.success("Refund decision recorded.", { id: tid });
    } catch (e) { toast.error(e instanceof Error ? e.message : "Decision failed.", { id: tid }); }
    finally { setBusy(false); }
  }
  return <section className="state-card workspace-panels"><h2>Refunds</h2>
    {!access && !preview ? <form className="workspace-panels" onSubmit={e => { e.preventDefault(); setAccess({ actor: actor.trim(), token }); setToken(""); }}>
      <p className="muted">Support access requires the configured support token.</p>
      <label htmlFor="support-actor">Support actor ID</label><Input id="support-actor" value={actor} required maxLength={100} onChange={e => setActor(e.target.value)} />
      <label htmlFor="support-token">Support token</label><Input id="support-token" type="password" value={token} required onChange={e => setToken(e.target.value)} />
      <Button type="submit">Open support queue</Button>
    </form> : <>
      {!preview && <Button onClick={() => { setAccess(null); setItems([]); setError(""); setPage(0); }}>Close support access</Button>}
      {error && <p role="alert">{error}</p>}
      {!error && !items.length && <p role="status">No pending refunds on this page.</p>}
      <label htmlFor="decision-reason">Decision reason</label><Input id="decision-reason" value={reason} maxLength={500} onChange={e => setReason(e.target.value)} />
      {items.map(r => <div className="inbox-row" key={r.id}><div><strong>{r.reference}</strong><p>Payment {r.paymentReference} · {money(r.amount)}</p><p>{r.reason} · {r.status}</p></div>
        {r.status === "REQUESTED" && <div className="actions"><Button disabled={busy || !reason.trim()} onClick={() => void decide(r.id, "approve")}>Approve</Button>
        <Button disabled={busy || !reason.trim()} onClick={() => void decide(r.id, "reject")}>Reject</Button></div>}</div>)}
      <div className="actions"><Button disabled={!page} onClick={() => setPage(n => n - 1)}>Previous</Button>
      <Button disabled={!more} onClick={() => setPage(n => n + 1)}>Next</Button></div>
    </>}
  </section>;
}


export function LiveRefundDetails({ paymentId, onOriginal, preview = false }: { paymentId: string; onOriginal: () => void; preview?: boolean }) {
  const [refund, setRefund] = useState<RefundView | null>(null);
  const [error, setError] = useState("");
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    let active = true;
    api<Status>("/workspace/refunds/" + paymentId, undefined, undefined, preview)
      .then(r => { if (active) { setRefund(r.refund); setError(r.refund ? "" : "Refund not found."); } })
      .catch(e => { if (active) setError(e.message); });
    return () => { active = false; };
  }, [paymentId, revision, preview]);
  return <section className="state-card workspace-panels">
    <div className="section-head"><h2>Refund details</h2><Button onClick={() => setRevision(n => n + 1)}>Refresh</Button></div>
    {error ? <p role="alert">{error}</p> : !refund ? <p role="status">Loading refund…</p> : <>
      <strong>{refund.status}</strong>
      <dl className="detail-grid">
        <div><dt>Refund reference</dt><dd>{refund.reference}</dd></div>
        <div><dt>Refund amount</dt><dd>{money(refund.amount)}</dd></div>
        <div><dt>Created</dt><dd>{new Date(refund.createdAt).toLocaleString()}</dd></div>
        <div><dt>Original payment</dt><dd>{refund.paymentReference}</dd></div>
      </dl>
      <p>{refund.decisionReason ?? refund.reason}</p>
      <Button onClick={onOriginal}>View original payment</Button>
    </>}
  </section>;
}
