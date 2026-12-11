from decimal import Decimal
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
import time
from urllib.parse import urlparse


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

    def do_GET(self):
        path = urlparse(self.path).path
        if path == "/actuator/health":
            return self.send_json(200, {"status": "UP"})
        if path.startswith("/api/payments/"):
            ref = path.rsplit("/", 1)[-1]
            payment = self.payments.get(ref)
            if payment and payment.get("status") == "PENDING" and time.time() >= payment["settlesAt"]:
                payment.update({"status": payment["finalStatus"], "settlesAt": None})
                payment.pop("finalStatus", None)
            return self.send_json(200 if payment else 404, payment or {"reason": "Payment not found"})
        return self.send_json(404, {"reason": "Not found"})

    def do_POST(self):
        body = json.loads(self.rfile.read(int(self.headers.get("Content-Length", "0"))))
        if self.path == "/api/inquiries":
            delay = float(os.getenv("ELECTROCO_INQUIRY_DELAY_SECONDS", "0"))
            time.sleep(max(0, delay))
            meter = body.get("meterNumber", "")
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
                       "reason": "Configured mock refusal" if status == "FAILED" else None}
            )
            self.payments[ref] = payment
            return self.send_json(200, payment)
        return self.send_json(404, {"reason": "Not found"})


ThreadingHTTPServer(("0.0.0.0", int(os.getenv("PORT", "8080"))), Handler).serve_forever()
