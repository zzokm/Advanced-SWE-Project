"""Exercise registration -> wallet top-up -> bill inquiry -> ElectroCo payment in Compose."""

from datetime import date
from decimal import Decimal
import json
import os
import time
import urllib.error
import urllib.request
from uuid import uuid4


BASE_URL = os.environ.get("PAYLINK_BASE_URL", "http://localhost:8080")


def call(path, payload=None, headers=None, raw_body=None, content_type="application/json"):
    if raw_body is not None:
        body = raw_body.encode("utf-8") if isinstance(raw_body, str) else raw_body
    elif payload is None:
        body = None
    else:
        body = json.dumps(payload).encode("utf-8")
    request_headers = {"Accept": "application/json"}
    if body is not None:
        request_headers["Content-Type"] = content_type
    if headers:
        request_headers.update(headers)
    request = urllib.request.Request(BASE_URL + path, data=body, headers=request_headers)
    try:
        with urllib.request.urlopen(request, timeout=15) as response:
            resp_type = response.headers.get_content_type()
            data = response.read()
            return None if not data else (data.decode("utf-8") if resp_type == "text/plain" else json.loads(data))
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"{request.method} {path} returned HTTP {error.code}: {detail}") from error


def post_multipart_csv(path, csv_content, headers):
    boundary = f"----PayLinkBoundary{uuid4().hex}"
    body = (
        f"--{boundary}\r\n"
        'Content-Disposition: form-data; name="file"; filename="settlement.csv"\r\n'
        "Content-Type: text/csv\r\n\r\n"
        f"{csv_content}\r\n"
        f"--{boundary}--\r\n"
    )
    merged = dict(headers)
    return call(
        path,
        headers=merged,
        raw_body=body,
        content_type=f"multipart/form-data; boundary={boundary}",
    )


def main():
    unique = uuid4().hex
    billers = call("/api/v1/billers")
    electroco = next((entry for entry in billers if entry["code"] == "ELECTROCO"), None)
    if electroco is None:
        raise RuntimeError("ElectroCo is missing from the seeded biller catalog")
    service = next((entry for entry in electroco["services"] if entry["name"] == "Electricity bill"), None)
    if service is None:
        raise RuntimeError("ElectroCo electricity service is missing from the catalog")

    customer = call("/api/v1/customers", {
        "name": "Compose journey check",
        "phone": f"011{int(unique[:8], 16) % 100_000_000:08d}",
    })
    wallet_id = customer["walletId"]
    call(f"/api/v1/wallets/{wallet_id}/top-ups", {
        "amount": "500.00",
        "method": "CARD",
        "reference": "ci-topup-" + unique,
        "cardToken": "ci-test-token",
    })

    meter = "CI-METER-" + unique[:8]
    inquiry = call("/api/v1/payments/inquiry", {
        "customerId": customer["customerId"],
        "billerId": electroco["id"],
        "serviceId": service["id"],
        "customerReference": meter,
    })
    bill_amount = Decimal(str(inquiry["billAmount"]))
    if bill_amount <= 0:
        raise RuntimeError(f"ElectroCo inquiry returned a non-positive amount: {bill_amount}")

    payment = call("/api/v1/payments", {
        "customerId": customer["customerId"],
        "walletId": wallet_id,
        "billerId": electroco["id"],
        "serviceId": service["id"],
        "billAmount": format(bill_amount, ".2f"),
        "customerInput": {"meterNumber": meter},
    }, headers={"Idempotency-Key": "ci-payment-" + unique})
    if payment["status"] != "COMPLETED":
        raise RuntimeError(f"ElectroCo payment did not complete: {payment}")

    balance = call(f"/api/v1/wallets/{wallet_id}/balance")
    available = Decimal(str(balance["available"]))
    held = Decimal(str(balance["held"]))
    expected_total = Decimal(str(payment["totalAmount"]))
    if held != Decimal("0.00") or available != Decimal("500.00") - expected_total:
        raise RuntimeError(f"Unexpected post-payment wallet balances: {balance}; total={expected_total}")

    # UA-INT-01: Support payment lookup, admin daily totals, and reconciliation slice.
    support_headers = {"X-Actor-Id": "support-ci", "X-Actor-Role": "SUPPORT"}
    admin_headers = {"X-Actor-Id": "admin-ci", "X-Actor-Role": "ADMIN"}

    history = call(f"/api/v1/support/payments/{payment['reference']}", headers=support_headers)
    if history["payment"]["state"] != "COMPLETED":
        raise RuntimeError(f"Support payment lookup returned unexpected status: {history}")

    today = date.today().isoformat()
    totals = call(f"/api/v1/admin/reports/daily-totals?date={today}", headers=admin_headers)
    if int(totals.get("completedCount", 0)) < 1:
        raise RuntimeError(f"Admin daily totals did not count completed payment: {totals}")

    csv_body = (
        "payment_reference,biller_reference,amount,paid_at\n"
        f"{payment['reference']},ELEC-CI-{unique[:8]},{format(bill_amount, '.2f')},{today}T12:00:00+02:00\n"
    )
    imported = post_multipart_csv(
        f"/api/v1/reconciliation/settlements/ELECTROCO/{today}", csv_body, support_headers
    )
    if not imported.get("settlementId"):
        raise RuntimeError(f"Settlement import failed: {imported}")

    reports_path = f"/api/v1/reconciliation/reports?billerCode=ELECTROCO&date={today}"
    reports = []
    for attempt in range(30):
        reports = call(reports_path, headers=support_headers)
        if reports:
            break
        if attempt < 29:
            time.sleep(1)
    if not reports:
        raise RuntimeError("Reconciliation reports endpoint returned no reports after import")

    print("Compose API/database journey passed: register, top-up, ElectroCo pay, balance, support, daily totals & reconciliation.")


if __name__ == "__main__":
    main()
