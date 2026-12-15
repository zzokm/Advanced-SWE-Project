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

from server import Handler, settlement_csv, signed_callback


class TopUpNetMockTests(unittest.TestCase):
    def setUp(self):
        self.previous = {key: os.environ.get(key) for key in (
            "TOPUPNET_CALLBACK_DELAY_SECONDS", "TOPUPNET_CALLBACK_URL", "TOPUPNET_CALLBACK_SECRET")}
        os.environ["TOPUPNET_CALLBACK_DELAY_SECONDS"] = "60"
        os.environ.pop("TOPUPNET_CALLBACK_URL", None)
        os.environ.pop("TOPUPNET_CALLBACK_SECRET", None)
        class TestHandler(Handler):
            payments = {}
        self.handler = TestHandler
        self.server = ThreadingHTTPServer(("127.0.0.1", 0), TestHandler)
        self.thread = Thread(target=self.server.serve_forever, daemon=True)
        self.thread.start()
        self.base = f"http://127.0.0.1:{self.server.server_port}"

    def tearDown(self):
        self.server.shutdown()
        self.server.server_close()
        self.thread.join(timeout=2)
        for key, value in self.previous.items():
            if value is None:
                os.environ.pop(key, None)
            else:
                os.environ[key] = value

    def pay(self, reference="PAY-1"):
        body = (f'{{"paymentReference":"{reference}","mobileNumber":"01012345678",'
                '"amount":"50.00"}').encode()
        request = Request(self.base + "/api/payments", data=body,
                          headers={"Content-Type": "application/json"})
        with urlopen(request) as response:
            return response.status, response.read().decode()

    def test_payment_returns_accepted_and_is_idempotent_by_reference(self):
        status, first = self.pay()
        self.assertEqual(202, status)
        self.assertIn('"status": "ACCEPTED"', first)
        _, second = self.pay()
        self.assertEqual(first, second)
        self.assertEqual(1, len(self.handler.payments))

    def test_settlement_only_contains_successful_payments_and_supports_discrepancy(self):
        self.handler.payments = {
            "PAY-1": {"status": "SUCCESS", "providerReference": "TOPUP-PAY-1", "amount": "50.00",
                      "paidAt": "2026-12-12T14:03:11+02:00"},
            "PAY-2": {"status": "FAILED", "providerReference": "TOPUP-PAY-2", "amount": "10.00",
                      "paidAt": None},
        }
        csv_text = settlement_csv(date(2026, 12, 12), self.handler.payments)
        self.assertEqual(["payment_reference", "biller_reference", "amount", "paid_at"],
                         next(csv.reader(StringIO(csv_text))))
        self.assertEqual(1, len(list(csv.DictReader(StringIO(csv_text)))))
        self.assertEqual(2, len(list(csv.DictReader(StringIO(settlement_csv(
            date(2026, 12, 12), self.handler.payments, "add"))))))
        self.assertEqual(0, len(list(csv.DictReader(StringIO(settlement_csv(
            date(2026, 12, 12), self.handler.payments, "drop"))))))

    def test_callback_signature_is_hmac_sha256_over_exact_body(self):
        body, signature = signed_callback({"eventId": "e1", "status": "SUCCESS"}, "secret")
        import hashlib
        import hmac
        self.assertEqual(hmac.new(b"secret", body, hashlib.sha256).hexdigest(), signature)

    def test_bad_settlement_day_is_rejected(self):
        with self.assertRaises(HTTPError) as error:
            urlopen(self.base + "/api/settlements/not-a-date")
        self.assertEqual(400, error.exception.code)


if __name__ == "__main__":
    unittest.main()
