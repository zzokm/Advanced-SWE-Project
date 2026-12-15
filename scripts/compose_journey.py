"""Exercise registration -> wallet top-up -> bill inquiry -> ElectroCo payment in Compose."""

from decimal import Decimal
import json
import os
import urllib.error
import urllib.request
from uuid import uuid4


BASE_URL = os.environ.get("PAYLINK_BASE_URL", "http://localhost:8080")


def call(path, payload=None, headers=None):
    body = None if payload is None else json.dumps(payload).encode("utf-8")
    request_headers = {"Accept": "application/json"}
    if body is not None:
        request_headers["Content-Type"] = "application/json"
    if headers:
        request_headers.update(headers)
    request = urllib.request.Request(BASE_URL + path, data=body, headers=request_headers)
    try:
        with urllib.request.urlopen(request, timeout=15) as response:
            content_type = response.headers.get_content_type()
            data = response.read()
            return None if not data else (data.decode("utf-8") if content_type == "text/plain" else json.loads(data))
    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"{request.method} {path} returned HTTP {error.code}: {detail}") from error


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

    print("Compose API/database journey passed: register, wallet top-up, ElectroCo inquiry, payment and balance.")


if __name__ == "__main__":
    main()
