"use client";
import { useEffect, useRef, useState } from "react";
import { toast } from "sonner";
import { api, decode, money } from "../lib/api";
import { Button, Input, Overlay } from "./ui";

export type RefundView = { id: string; paymentId: string; paymentReference: string; reference: string; amount: string; status: string;
  reason: string; createdAt: string; decidedAt?: string; decisionReason?: string };
type Status = { refund: RefundView | null };
type Page = { items: RefundView[]; hasMore: boolean };

export function LiveRefundPanel({ paymentId, preview = false, onStatus, onRefund }: { paymentId: string; preview?: boolean; onStatus?: (refund: RefundView | null) => void; onRefund?: () => void }) {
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
        <dl className="detail-grid refund-fields">
          <div><dt>Refund request reference</dt><dd>{refund.reference}</dd></div>
          <div><dt>Status</dt><dd>{refund.status}</dd></div>
          <div><dt>Amount</dt><dd>{money(refund.amount)}</dd></div>
          <div><dt>Original payment reference</dt><dd>{refund.paymentReference}</dd></div>
          <div><dt>Request reason</dt><dd>{refund.reason}</dd></div>
          {refund.decisionReason && <div><dt>{refund.status === "APPROVED" ? "Approval reason" : "Rejection reason"}</dt><dd>{refund.decisionReason}</dd></div>}
          {refund.status === "APPROVED" && <div><dt>Refund transaction reference</dt><dd>{refund.reference}</dd></div>}
        </dl>
        {refund.status === "APPROVED" && <p className="feedback">Refund credited to your wallet as a separate transaction. {onRefund && <Button className="subtle-action-button" onClick={onRefund}>View refund transaction</Button>}</p>}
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
  const response = await fetch("/api/v1/support" + path, {
    method: reason === undefined ? "GET" : "POST", cache: "no-store",
    headers: { "Content-Type": "application/json", "X-Support-Token": token, "X-Actor-Id": actor },
    body: reason === undefined ? undefined : JSON.stringify({ reason }),
  });
  if (!response.ok) throw new SupportError(response.status);
  return decode<T>(await response.text());
}

class SupportError extends Error {
  constructor(readonly status: number) { super("Support request failed. Please try again."); }
}
const supportStorageKey = "paylink-support-access";
type Verification = { id: string; customerId: string; documentRef: string; createdAt: string; status: string };
type SupportPayment = { reference: string; biller: string; billAmount: string; feeAmount: string; totalAmount: string; status: string };

export function VerificationSupport() { return <LiveRefundSupport verification />; }

export function LiveRefundSupport({ preview = false, verification = false }: { preview?: boolean; verification?: boolean }) {
  const endpoint = verification ? "/verifications" : "/refunds";
  const [verifications, setVerifications] = useState<Verification[]>([]);
  const [details, setDetails] = useState<{ id: string; payment?: SupportPayment; error?: string } | null>(null);
  const [checking, setChecking] = useState(!preview);
  const restoring = useRef(false);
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
    if (preview) return;
    const timer = setTimeout(() => {
      try {
        const saved = JSON.parse(localStorage.getItem(supportStorageKey) ?? "null");
        if (saved?.actor && saved?.token) {
          restoring.current = true;
          setAccess(saved);
        }
        else setChecking(false);
      } catch { setChecking(false); }
    }, 0);
    return () => clearTimeout(timer);
  }, [preview]);
  function signOut() {
    localStorage.removeItem(supportStorageKey);
    setAccess(null); setChecking(false); setItems([]); setVerifications([]); setPage(0); setError(""); setDetails(null);
  }
  useEffect(() => {
    if (!access && !preview) return;
    let active = true;
    (preview ? api<Page>("/workspace/preview-refunds?page=" + page, undefined, undefined, true) : supportApi<{ items: RefundView[]; hasMore: boolean } | { items: Verification[]; hasMore: boolean }>(endpoint + "?page=" + page, access!.token, access!.actor))
      .then(r => {
        if (!active) return;
        if (verification) setVerifications(r.items as Verification[]);
        else setItems(r.items as RefundView[]);
        if (access) localStorage.setItem(supportStorageKey, JSON.stringify(access));
        setMore(r.hasMore); setError("");
      })
      .catch(e => {
        if (!active) return;
        if (restoring.current || (e instanceof SupportError && [401, 403].includes(e.status))) {
          localStorage.removeItem(supportStorageKey);
          setAccess(null); setItems([]); setVerifications([]); setPage(0);
        } else setError(e.message);
      })
      .finally(() => { if (active) { restoring.current = false; setChecking(false); } });
    return () => { active = false; };
  }, [access, endpoint, page, preview, verification]);
  async function decide(id: string, action: "approve" | "reject") {
    if ((!access && !preview) || ((!verification || action === "reject") && !reason.trim()) || busy) return;
    setBusy(true);
    const tid = toast.loading("Recording decision…");
    try {
      if (preview) {
        const updated = await api<RefundView>("/workspace/preview-refunds/" + id + "/" + action, { reason: reason.trim() }, undefined, true);
        setItems(old => old.map(r => r.id === id ? updated : r));
      } else {
        await supportApi(endpoint + "/" + id + "/" + action, access!.token, access!.actor, reason.trim());
        setItems(old => old.filter(r => r.id !== id));
        setVerifications(old => old.filter(r => r.id !== id));
      }
      setReason("");
      toast.success("Refund decision recorded.", { id: tid });
    } catch (e) {
      if (e instanceof SupportError && [401, 403].includes(e.status)) { signOut(); toast.dismiss(tid); }
      else toast.error(e instanceof Error ? e.message : "Decision failed.", { id: tid });
    }
    finally { setBusy(false); }
  }
  async function showPayment(id: string) {
    setDetails({ id });
    try {
      const payment = preview
        ? await api<SupportPayment>("/workspace/payments/" + id, undefined, undefined, true)
        : await supportApi<SupportPayment>("/refunds/payments/" + id, access!.token, access!.actor);
      setDetails(current => current?.id === id ? { id, payment } : current);
    } catch (e) {
      if (e instanceof SupportError && [401, 403].includes(e.status)) signOut();
      else setDetails(current => current?.id === id ? { id, error: "Could not load payment details." } : current);
    }
  }
  return <section className="state-card workspace-panels">
    <div className="section-head">
      <h2>{verification ? "Verification queue" : "Refunds"}</h2>
      {!preview && access && !checking && <Button onClick={signOut}>Close support access</Button>}
    </div>
    {checking ? <p role="status">Checking support access…</p> : !access && !preview ? <form className="workspace-panels" onSubmit={e => { e.preventDefault(); setChecking(true); setAccess({ actor: actor.trim(), token }); setToken(""); }}>
      <p className="muted">Support access requires the configured support token.</p>
      <label htmlFor="support-actor">Support actor ID</label><Input id="support-actor" value={actor} required maxLength={100} onChange={e => setActor(e.target.value)} />
      <label htmlFor="support-token">Support token</label><Input id="support-token" type="password" value={token} required onChange={e => setToken(e.target.value)} />
      <Button type="submit">Open support queue</Button>
    </form> : <>
      {error && <p role="alert">{error}</p>}
      {!error && !(verification ? verifications.length : items.length) && <p role="status">No pending {verification ? "verification requests" : "refunds"} on this page.</p>}
      <label htmlFor="decision-reason">{verification ? "Rejection reason" : "Decision reason"}</label><Input id="decision-reason" value={reason} maxLength={500} onChange={e => setReason(e.target.value)} />
      {verifications.map(r => <article className="support-record workspace-panels" key={r.id}>
        <dl className="detail-grid refund-fields">
          <div><dt>Request ID</dt><dd>{r.id}</dd></div><div><dt>Status</dt><dd>{r.status}</dd></div>
          <div><dt>Customer ID</dt><dd>{r.customerId}</dd></div><div><dt>Document reference</dt><dd>{r.documentRef}</dd></div>
          <div><dt>Submitted</dt><dd>{new Date(r.createdAt).toLocaleString()}</dd></div>
        </dl>
        <div className="actions"><Button disabled={busy} onClick={() => void decide(r.id, "approve")}>Approve</Button>
        <Button disabled={busy || !reason.trim()} onClick={() => void decide(r.id, "reject")}>Reject</Button></div>
      </article>)}
      {items.map(r => <article className="support-record workspace-panels" key={r.id}>
        <dl className="detail-grid refund-fields">
          <div><dt>Refund reference</dt><dd>{r.reference}</dd></div><div><dt>Status</dt><dd>{r.status}</dd></div>
          <div><dt>Original payment</dt><dd>{r.paymentReference}</dd></div><div><dt>Amount</dt><dd>{money(r.amount)}</dd></div>
          <div><dt>Refund reason</dt><dd>{r.reason}</dd></div>
          {r.decisionReason && <div><dt>Decision reason</dt><dd>{r.decisionReason}</dd></div>}
        </dl>
        <div className="actions"><Button onClick={() => void showPayment(r.paymentId)}>Details</Button></div>
        {r.status === "REQUESTED" && <div className="actions"><Button disabled={busy || !reason.trim()} onClick={() => void decide(r.id, "approve")}>Approve</Button>
        <Button disabled={busy || !reason.trim()} onClick={() => void decide(r.id, "reject")}>Reject</Button></div>}</article>)}
      <div className="actions"><Button disabled={!page} onClick={() => setPage(n => n - 1)}>Previous</Button>
      <Button disabled={!more} onClick={() => setPage(n => n + 1)}>Next</Button></div>
    </>}
    <Overlay open={Boolean(details)} onOpenChange={open => { if (!open) setDetails(null); }} title="Payment details" description="Original payment for this refund request">
      {details?.error ? <p role="alert">{details.error}</p> : details?.payment ? <dl className="detail-grid refund-fields">
        <div><dt>Reference</dt><dd>{details.payment.reference}</dd></div><div><dt>Biller</dt><dd>{details.payment.biller}</dd></div>
        <div><dt>Status</dt><dd>{details.payment.status}</dd></div><div><dt>Bill amount</dt><dd>{money(details.payment.billAmount)}</dd></div>
        <div><dt>Fee</dt><dd>{money(details.payment.feeAmount)}</dd></div><div><dt>Total</dt><dd>{money(details.payment.totalAmount)}</dd></div>
      </dl> : <p role="status">Loading payment details…</p>}
    </Overlay>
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
      <dl className="detail-grid refund-fields">
        <div><dt>Refund reference</dt><dd>{refund.reference}</dd></div>
        <div><dt>Refund amount</dt><dd>{money(refund.amount)}</dd></div>
        <div><dt>Created</dt><dd>{new Date(refund.createdAt).toLocaleString()}</dd></div>
        <div><dt>Original payment</dt><dd>{refund.paymentReference}</dd></div>
      </dl>
      <dl className="detail-grid refund-fields"><div><dt>Refund reason</dt><dd>{refund.reason}</dd></div>{refund.decisionReason && <div><dt>Decision reason</dt><dd>{refund.decisionReason}</dd></div>}</dl>
      <Button onClick={onOriginal}>View original payment</Button>
    </>}
  </section>;
}
