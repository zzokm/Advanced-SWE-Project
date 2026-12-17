import csv
from datetime import date
from decimal import Decimal
from http.server import ThreadingHTTPServer
from io import StringIO
from threading import Thread
from urllib.error import HTTPError
from urllib.request import Request, urlopen
import os
import unittest

from server import Handler, settlement_csv


class AquaCoMockTests(unittest.TestCase):
    def setUp(self):
        self.previous_delay = os.environ.get("AQUACO_DELAY_SECONDS")
        os.environ["AQUACO_DELAY_SECONDS"] = "2"
        self.payments = {
            "PAY-1": {"status": "PAID", "externalReference": "AQUA-1", "amount": "15.00",
                      "paidAt": "2026-12-12T14:03:11+02:00"},
            "PAY-2": {"status": "FAILED", "externalReference": "AQUA-2", "amount": "15.00",
                      "paidAt": "2026-12-12T14:03:12+02:00"},
        }
        class TestHandler(Handler):
            payments = self.payments
            bill_amount = Decimal("250.00")
        self.handler = TestHandler
        self.server = ThreadingHTTPServer(("127.0.0.1", 0), TestHandler)
        self.thread = Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        self.base = f"http://127.0.0.1:{self.server.server_port}"

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=2)
        if self.previous_delay is None:
            os.environ.pop("AQUACO_DELAY_SECONDS", None)
        else:
            os.environ["AQUACO_DELAY_SECONDS"] = self.previous_delay

    def post_xml(self, path, xml):
        request = Request(self.base + path, data=xml.encode(), headers={"Content-Type": "application/xml"})
        with urlopen(request) as response:
            return response.status, response.read().decode()

    def test_inquiry_uses_contract_fields_and_returns_decimal_due(self):
        status, body = self.post_xml("/soap/inquiry", "<InquiryRequest><AccountNo>W-1</AccountNo></InquiryRequest>")
        self.assertEqual(200, status)
        self.assertIn("<InvoiceRef>W-1</InvoiceRef>", body)
        self.assertIn("<DueAmount>250.00</DueAmount>", body)

    def test_payment_above_due_is_refused_and_not_added_to_settlement(self):
        status, body = self.post_xml("/soap/payment", "<PaymentRequest><InvoiceRef>W-1</InvoiceRef>"
            "<PaymentReference>PAY-3</PaymentReference><PaidAmount>250.01</PaidAmount></PaymentRequest>")
        self.assertEqual(200, status)
        self.assertIn("<ResultCode>12</ResultCode>", body)
        rows = list(csv.DictReader(StringIO(settlement_csv(date(2026, 12, 12), self.handler.payments))))
        self.assertNotIn("PAY-3", {row["payment_reference"] for row in rows})

    def test_settlement_contract_and_discrepancy_modes(self):
        normal = settlement_csv(date(2026, 12, 12), self.payments)
        self.assertEqual(["payment_reference", "biller_reference", "amount", "paid_at"],
                         next(csv.reader(StringIO(normal))))
        self.assertEqual(1, len(list(csv.DictReader(StringIO(normal)))))
        self.assertEqual(0, len(list(csv.DictReader(StringIO(settlement_csv(
            date(2026, 12, 12), self.payments, "drop"))))))
        self.assertEqual(2, len(list(csv.DictReader(StringIO(settlement_csv(
            date(2026, 12, 12), self.payments, "add"))))))

    def test_settlement_endpoint_returns_csv_and_rejects_bad_day(self):
        with urlopen(self.base + "/api/settlements/2026-12-12") as response:
            self.assertEqual("text/csv; charset=utf-8", response.headers["Content-Type"])
            self.assertTrue(response.read().startswith(b"payment_reference,biller_reference,amount,paid_at\n"))
        with self.assertRaises(HTTPError) as error:
            urlopen(self.base + "/api/settlements/not-a-date")
        self.assertEqual(400, error.exception.code)


if __name__ == "__main__":
    unittest.main()
