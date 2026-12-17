from decimal import Decimal
import csv
from datetime import date, datetime
from io import StringIO
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import hashlib
import hmac
import json
import os
import time
from urllib.parse import unquote, urlparse
from zoneinfo import ZoneInfo


CAIRO = ZoneInfo("Africa/Cairo")
SETTLEMENT_COLUMNS = ("payment_reference", "biller_reference", "amount", "paid_at")


def settlement_csv(day, payments, discrepancy="none"):
    """Render accepted payments for the requested Africa/Cairo calendar day."""
    if discrepancy not in {"none", "add", "drop"}:
        raise ValueError("BILLER_SETTLEMENT_DISCREPANCY must be none, add, or drop")
    output = StringIO(newline="")
    writer = csv.writer(output, lineterminator="\n")
    writer.writerow(SETTLEMENT_COLUMNS)
    rows = []
    for reference, payment in payments.items():
        if payment.get("status") != "PAID" or not payment.get("paidAt"):
            continue
        paid_at = datetime.fromisoformat(payment["paidAt"])
        if paid_at.astimezone(CAIRO).date() != day:
            continue
        rows.append((paid_at, (reference, payment["externalReference"], payment["amount"], payment["paidAt"])))
    rows.sort(key=lambda row: (row[0], row[1][0]))
    if discrepancy == "drop" and rows:
        rows.pop()
    elif discrepancy == "add":
        fake_reference = "PAY-00000000-0000-0000-0000-000000000000"
        fake_paid_at = datetime.combine(day, datetime.min.time(), CAIRO)
        rows.append((fake_paid_at, (fake_reference, f"ELEC-PAY-{fake_reference}", "1.00",
                                    fake_paid_at.isoformat(timespec="seconds"))))
    for _, row in rows:
        writer.writerow(row)
    return output.getvalue()


class Handler(BaseHTTPRequestHandler):
    payments = {}

    def log_message(self, fmt, *args):
        print(fmt % args, flush=True)

    def send_json(self, status, payload):
        body = json.dumps(payload).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def valid_signature(self, canonical):
        key = os.getenv("ELECTROCO_V2_SIGNING_KEY", "")
        supplied = self.headers.get("X-ElectroCo-Signature", "")
        expected = hmac.new(key.encode(), canonical.encode(), hashlib.sha256).hexdigest()
        return bool(key) and hmac.compare_digest(expected, supplied)

    def do_GET(self):
        path = urlparse(self.path).path
        if path == "/actuator/health":
            return self.send_json(200, {"status": "UP"})
        if path.startswith("/api/settlements/"):
            raw_day = unquote(path.removeprefix("/api/settlements/"))
            try:
                day = date.fromisoformat(raw_day)
                if day.isoformat() != raw_day:
                    raise ValueError("day must use YYYY-MM-DD")
            except ValueError:
                return self.send_json(400, {"reason": "Settlement day must use YYYY-MM-DD"})
            body = settlement_csv(day, self.payments,
                                  os.getenv("BILLER_SETTLEMENT_DISCREPANCY", "none").lower())
            encoded = body.encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "text/csv; charset=utf-8")
            self.send_header("Content-Length", str(len(encoded)))
            self.end_headers()
            self.wfile.write(encoded)
            return
        if path.startswith("/api/payments/"):
            ref = path.rsplit("/", 1)[-1]
            if os.getenv("ELECTROCO_VERSION", "v1").lower() == "v2" and not self.valid_signature(ref):
                return self.send_json(401, {"reason": "Invalid signature"})
            payment = self.payments.get(ref)
            if payment and payment.get("status") == "PENDING" and time.time() >= payment["settlesAt"]:
                payment.update({"status": payment["finalStatus"], "settlesAt": None})
                payment.pop("finalStatus", None)
            return self.send_json(200 if payment else 404, payment or {"reason": "Payment not found"})
        return self.send_json(404, {"reason": "Not found"})

    def do_POST(self):
        body = json.loads(self.rfile.read(int(self.headers.get("Content-Length", "0"))))
        v2 = os.getenv("ELECTROCO_VERSION", "v1").lower() == "v2"
        if v2:
            if self.path == "/api/inquiries":
                canonical = body.get("meterId", "")
            elif self.path == "/api/payments":
                piasters = body.get("amountPiasters")
                if type(piasters) is not int or piasters < 0:
                    return self.send_json(400, {"reason": "Invalid amountPiasters"})
                canonical = f'{body.get("paymentReference", "")}\n{body.get("meterId", "")}\n{piasters}'
            else:
                return self.send_json(404, {"reason": "Not found"})
            if not self.valid_signature(canonical):
                return self.send_json(401, {"reason": "Invalid signature"})
        if self.path == "/api/inquiries":
            delay = float(os.getenv("ELECTROCO_INQUIRY_DELAY_SECONDS", "0"))
            time.sleep(max(0, delay))
            meter = body.get("meterId" if v2 else "meterNumber", "")
            if not meter:
                return self.send_json(400, {"reason": "meterNumber is required"})
            amount = Decimal(os.getenv("ELECTROCO_BILL_AMOUNT", "350.00"))
            return self.send_json(200, {"billerReference": f"ELEC-{meter}", "amount": str(amount),
                                        "currency": "EGP", "description": "Electricity bill"})
        if self.path == "/api/payments":
            ref = body["paymentReference"]
            delay = float(os.getenv("ELECTROCO_PAYMENT_DELAY_SECONDS", "0"))
            failure = ref.startswith("FAIL-")
            status = "FAILED" if failure else "PAID"
            if delay > 0:
                self.payments[ref] = {"status": "PENDING", "finalStatus": status,
                                      "settlesAt": time.time() + delay, "externalReference": f"ELEC-PAY-{ref}"}
                time.sleep(delay)
                payment = self.payments[ref]
                payment.update({"status": status, "settlesAt": None})
                payment.pop("finalStatus", None)
            else:
                payment = {"status": status, "externalReference": f"ELEC-PAY-{ref}"}
            payment.update({"externalReference": f"ELEC-PAY-{ref}",
                       "amount": format((Decimal(body["amountPiasters"]) / 100 if v2 else Decimal(str(body["amount"]))), ".2f"),
                       "paidAt": datetime.now(CAIRO).isoformat(timespec="seconds") if status == "PAID" else None,
                       "reason": "Configured mock refusal" if status == "FAILED" else None}
            )
            self.payments[ref] = payment
            return self.send_json(200, payment)
        return self.send_json(404, {"reason": "Not found"})


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", int(os.getenv("PORT", "8080"))), Handler).serve_forever()
