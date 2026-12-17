import csv
from datetime import date, datetime
from decimal import Decimal, InvalidOperation
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from io import StringIO
import os
import time
from urllib.parse import unquote, urlparse
from xml.etree import ElementTree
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
        if payment.get("status") != "PAID" or not payment.get("paidAt"):
            continue
        paid_at = datetime.fromisoformat(payment["paidAt"])
        if paid_at.astimezone(CAIRO).date() == day:
            rows.append((paid_at, (reference, payment["externalReference"], payment["amount"], payment["paidAt"])))
    rows.sort(key=lambda row: (row[0], row[1][0]))
    if discrepancy == "drop" and rows:
        rows.pop()
    elif discrepancy == "add":
        reference = "PAY-00000000-0000-0000-0000-000000000000"
        paid_at = datetime.combine(day, datetime.min.time(), CAIRO)
        rows.append((paid_at, (reference, f"AQUA-PAY-{reference}", "1.00", paid_at.isoformat(timespec="seconds"))))
    for _, row in rows:
        writer.writerow(row)
    return output.getvalue()


def _xml_response(code, **fields):
    root = ElementTree.Element("InquiryResponse")
    ElementTree.SubElement(root, "ResultCode").text = code
    for name, value in fields.items():
        ElementTree.SubElement(root, name).text = str(value)
    return ElementTree.tostring(root, encoding="utf-8", xml_declaration=True)


class Handler(BaseHTTPRequestHandler):
    payments = {}
    bill_amount = Decimal("250.00")

    def log_message(self, fmt, *args):
        print(fmt % args, flush=True)

    def send_json(self, status, payload):
        import json
        encoded = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(encoded)))
        self.end_headers()
        self.wfile.write(encoded)

    def send_xml(self, status, body):
        self.send_response(status)
        self.send_header("Content-Type", "application/xml; charset=utf-8")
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
            body = settlement_csv(day, self.payments, os.getenv("BILLER_SETTLEMENT_DISCREPANCY", "none").lower())
            encoded = body.encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "text/csv; charset=utf-8")
            self.send_header("Content-Length", str(len(encoded)))
            self.end_headers()
            return self.wfile.write(encoded)
        return self.send_json(404, {"reason": "Not found"})

    def do_POST(self):
        path = urlparse(self.path).path
        raw = self.rfile.read(int(self.headers.get("Content-Length", "0")))
        delay = float(os.getenv("AQUACO_DELAY_SECONDS", "3"))
        if delay < 2 or delay > 4:
            delay = 3
        time.sleep(delay)
        try:
            request = ElementTree.fromstring(raw)
        except ElementTree.ParseError:
            return self.send_xml(400, _xml_response("99", Message="Malformed XML"))

        if path == "/soap/inquiry":
            account = request.findtext("AccountNo", "").strip()
            if not account or account.startswith("UNKNOWN"):
                return self.send_xml(200, _xml_response("10", Message="Unknown account"))
            return self.send_xml(200, _xml_response("00", InvoiceRef=account,
                               DueAmount=format(self.bill_amount, ".2f"), Message="Water bill"))

        if path == "/soap/payment":
            invoice = request.findtext("InvoiceRef", "").strip()
            payment_ref = request.findtext("PaymentReference", "").strip()
            try:
                amount = Decimal(request.findtext("PaidAmount", ""))
                if not amount.is_finite() or amount <= 0 or amount.as_tuple().exponent < -2:
                    raise InvalidOperation
            except (InvalidOperation, ValueError):
                return self.send_xml(200, _xml_response("99", Message="Invalid payment amount"))
            if not invoice or invoice.startswith("UNKNOWN"):
                return self.send_xml(200, _xml_response("10", Message="Unknown invoice"))
            if amount > self.bill_amount:
                return self.send_xml(200, _xml_response("12", Message="Amount exceeds due amount"))
            if not payment_ref:
                return self.send_xml(200, _xml_response("99", Message="Payment reference is required"))
            external = f"AQUA-PAY-{payment_ref}"
            self.payments[payment_ref] = {
                "status": "PAID", "externalReference": external,
                "amount": format(amount, ".2f"),
                "paidAt": datetime.now(CAIRO).isoformat(timespec="seconds"),
            }
            return self.send_xml(200, _xml_response("00", TransactionNo=external, Message="Accepted"))
        return self.send_json(404, {"reason": "Not found"})


if __name__ == "__main__":
    Handler.bill_amount = Decimal(os.getenv("AQUACO_BILL_AMOUNT", "250.00"))
    ThreadingHTTPServer(("0.0.0.0", int(os.getenv("PORT", "8080"))), Handler).serve_forever()
