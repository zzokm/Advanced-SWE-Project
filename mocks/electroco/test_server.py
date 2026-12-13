import csv
from datetime import date
from io import StringIO
from http.server import ThreadingHTTPServer
from threading import Thread
from urllib.error import HTTPError
from urllib.request import urlopen
import unittest

from server import Handler, settlement_csv


class SettlementCsvTests(unittest.TestCase):
    def setUp(self):
        self.day = date(2026, 12, 12)
        self.payments = {
            "PAY-11111111-1111-1111-1111-111111111111": {
                "status": "PAID",
                "externalReference": "ELEC-PAY-PAY-11111111-1111-1111-1111-111111111111",
                "amount": "350.00",
                "paidAt": "2026-12-12T14:03:11+02:00",
            },
            "PAY-44444444-4444-4444-4444-444444444444": {
                "status": "PAID",
                "externalReference": "ELEC-PAY-PAY-44444444-4444-4444-4444-444444444444",
                "amount": "10.50",
                "paidAt": "2026-12-12T14:05:11+02:00",
            },
            "PAY-55555555-5555-5555-5555-555555555555": {
                "status": "PAID",
                "externalReference": "ELEC-PAY-PAY-55555555-5555-5555-5555-555555555555",
                "amount": "25.00",
                "paidAt": "2026-12-11T23:30:00+00:00",
            },
            "PAY-22222222-2222-2222-2222-222222222222": {
                "status": "FAILED",
                "externalReference": "ELEC-PAY-PAY-22222222-2222-2222-2222-222222222222",
                "amount": "25.00",
                "paidAt": "2026-12-12T14:04:11+02:00",
            },
            "PAY-33333333-3333-3333-3333-333333333333": {
                "status": "PAID",
                "externalReference": "ELEC-PAY-PAY-33333333-3333-3333-3333-333333333333",
                "amount": "10.50",
                "paidAt": "2026-12-11T23:30:00+02:00",
            },
        }

    def rows(self, discrepancy="none"):
        return list(csv.DictReader(StringIO(settlement_csv(self.day, self.payments, discrepancy))))

    def test_includes_only_accepted_payments_on_cairo_day(self):
        content = settlement_csv(self.day, self.payments)
        reader = csv.DictReader(StringIO(content))
        self.assertEqual(
            ["payment_reference", "biller_reference", "amount", "paid_at"], reader.fieldnames
        )
        rows = list(reader)
        self.assertEqual(3, len(rows))
        by_reference = {row["payment_reference"]: row for row in rows}
        self.assertEqual("350.00", by_reference["PAY-11111111-1111-1111-1111-111111111111"]["amount"])
        self.assertEqual("2026-12-11T23:30:00+00:00",
                         by_reference["PAY-55555555-5555-5555-5555-555555555555"]["paid_at"])

    def test_drop_switch_removes_an_accepted_row(self):
        self.assertEqual(2, len(self.rows("drop")))

    def test_add_switch_emits_a_reconcilable_discrepancy_row(self):
        rows = self.rows("add")
        self.assertEqual(4, len(rows))
        discrepancy = next(row for row in rows if row["payment_reference"] == "PAY-00000000-0000-0000-0000-000000000000")
        self.assertEqual("1.00", discrepancy["amount"])
        self.assertTrue(discrepancy["paid_at"].endswith("+02:00"))

    def test_settlement_endpoint_returns_csv_and_rejects_invalid_day(self):
        class TestHandler(Handler):
            payments = self.payments

            def do_GET(self):
                import os
                previous = os.environ.get("BILLER_SETTLEMENT_DISCREPANCY")
                os.environ["BILLER_SETTLEMENT_DISCREPANCY"] = "none"
                try:
                    super().do_GET()
                finally:
                    if previous is None:
                        os.environ.pop("BILLER_SETTLEMENT_DISCREPANCY", None)
                    else:
                        os.environ["BILLER_SETTLEMENT_DISCREPANCY"] = previous

        server = ThreadingHTTPServer(("127.0.0.1", 0), TestHandler)
        thread = Thread(target=server.serve_forever, daemon=True)
        thread.start()
        try:
            with urlopen(f"http://127.0.0.1:{server.server_port}/api/settlements/2026-12-12") as response:
                self.assertEqual("text/csv; charset=utf-8", response.headers["Content-Type"])
                self.assertTrue(response.read().startswith(b"payment_reference,biller_reference,amount,paid_at\n"))
            with self.assertRaises(HTTPError) as error:
                urlopen(f"http://127.0.0.1:{server.server_port}/api/settlements/not-a-date")
            self.assertEqual(400, error.exception.code)
        finally:
            server.shutdown()
            server.server_close()
            thread.join(timeout=2)


if __name__ == "__main__":
    unittest.main()
