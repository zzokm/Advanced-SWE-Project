import csv
from datetime import date, datetime
from decimal import Decimal, InvalidOperation
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from io import StringIO
import hashlib
import hmac
import json
import os
import re
import threading
import time
from urllib.error import URLError
from urllib.parse import unquote, urlparse
from urllib.request import Request, urlopen
from uuid import uuid4
from zoneinfo import ZoneInfo


CAIRO = ZoneInfo("Africa/Cairo")
COLUMNS = ("payment_reference", "biller_reference", "amount", "paid_at")


def settlement_csv(day, payments, discrepancy="none"):
    if discrepancy not in {"none", "add", "drop"}:
        raise ValueError("BILLER_SETTLEMENT_DISCREPANCY must be none, add, or drop")
    output = StringIO(newline="")
    writer = csv.writer(output, lineterminator="\n")
    writer.writerow(COLUMNS)
    rows = []
    for reference, payment in payments.items():
        if payment.get("status") != "SUCCESS" or not payment.get("paidAt"):
            continue
        paid_at = datetime.fromisoformat(payment["paidAt"])
        if paid_at.astimezone(CAIRO).date() == day:
            rows.append((paid_at, (reference, payment["providerReference"], payment["amount"], payment["paidAt"])))
    rows.sort(key=lambda row: (row[0], row[1][0]))
    if discrepancy == "drop" and rows:
        rows.pop()
    elif discrepancy == "add":
        reference = "PAY-00000000-0000-0000-0000-000000000000"
        paid_at = datetime.combine(day, datetime.min.time(), CAIRO)
        rows.append((paid_at, (reference, f"TOPUP-PAY-{reference}", "1.00", paid_at.isoformat(timespec="seconds"))))
    for _, row in rows:
        writer.writerow(row)
    return output.getvalue()


def signed_callback(payload, secret):
    body = json.dumps(payload, separators=(",", ":")).encode("utf-8")
    signature = hmac.new(secret.encode("utf-8"), body, hashlib.sha256).hexdigest()
    return body, signature


class Handler(BaseHTTPRequestHandler):
    payments = {}
    lock = threading.Lock()

    def log_message(self, fmt, *args):
        print(fmt % args, flush=True)

    def send_json(self, status, payload):
        body = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        path = urlparse(self.path).path
        if path == "/actuator/health":
            return self.send_json(200, {"status": "UP"})
        if path.startswith("/api/settlements/"):
            raw_day = unquote(path.removeprefix("/api/settlements/"))
            try:
                day = date.fromisoformat(raw_day)
                if day.isoformat() != raw_day:
                    raise ValueError("bad day")
            except ValueError:
                return self.send_json(400, {"reason": "Settlement day must use YYYY-MM-DD"})
            content = settlement_csv(day, self.payments,
                    os.getenv("BILLER_SETTLEMENT_DISCREPANCY", "none").lower()).encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "text/csv; charset=utf-8")
            self.send_header("Content-Length", str(len(content)))
            self.end_headers()
            return self.wfile.write(content)
        return self.send_json(404, {"reason": "Not found"})

    def do_POST(self):
        if urlparse(self.path).path != "/api/payments":
            return self.send_json(404, {"reason": "Not found"})
        try:
            request = json.loads(self.rfile.read(int(self.headers.get("Content-Length", "0"))))
            reference = request["paymentReference"]
            mobile = request["mobileNumber"]
            raw_amount = request["amount"]
            amount = Decimal(raw_amount)
            if (not reference or not mobile or not isinstance(raw_amount, str)
                    or not re.fullmatch(r"\d+\.\d{2}", raw_amount)
                    or not amount.is_finite() or amount <= 0):
                raise ValueError("invalid payment")
        except (KeyError, TypeError, ValueError, InvalidOperation, json.JSONDecodeError):
            return self.send_json(400, {"reason": "Invalid payment request"})

        with self.lock:
            payment = self.payments.get(reference)
            if payment is None:
                payment = {
                    "status": "ACCEPTED",
                    "providerReference": f"TOPUP-PAY-{reference}",
                    "amount": format(amount, ".2f"),
                    "mobileNumber": mobile,
                    "paidAt": None,
                }
                self.payments[reference] = payment
                threading.Thread(target=self._complete, args=(reference,), daemon=True).start()
        return self.send_json(202, {"status": "ACCEPTED", "providerReference": payment["providerReference"]})

    def _complete(self, reference):
        delay = max(0.0, float(os.getenv("TOPUPNET_CALLBACK_DELAY_SECONDS", "60")))
        time.sleep(delay)
        success = os.getenv("TOPUPNET_FINAL_STATUS", "SUCCESS").upper() == "SUCCESS"
        with self.lock:
            payment = self.payments[reference]
            payment["status"] = "SUCCESS" if success else "FAILED"
            payment["paidAt"] = datetime.now(CAIRO).isoformat(timespec="seconds") if success else None
        callback_url = os.getenv("TOPUPNET_CALLBACK_URL", "").strip()
        secret = os.getenv("TOPUPNET_CALLBACK_SECRET", "")
        if not callback_url or not secret:
            return
        payload = {
            "eventId": str(uuid4()),
            "providerReference": payment["providerReference"],
            "status": "SUCCESS" if success else "FAILED",
            "reason": None if success else "Configured mock refusal",
            "occurredAt": datetime.now(CAIRO).isoformat(timespec="seconds"),
        }
        body, signature = signed_callback(payload, secret)
        repeat = 2 if os.getenv("TOPUPNET_DUPLICATE_CALLBACK", "false").lower() == "true" and success else 1
        for _ in range(repeat):
            try:
                req = Request(callback_url, data=body,
                        headers={"Content-Type": "application/json", "X-TopUpNet-Signature": signature})
                with urlopen(req, timeout=5):
                    pass
            except (URLError, TimeoutError) as exc:
                print(f"Callback delivery failed: {type(exc).__name__}", flush=True)


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", int(os.getenv("PORT", "8080"))), Handler).serve_forever()
