package com.paylink.payment.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.AssertTrue;
import java.util.UUID;
import java.util.Map;

/**
 * Request body for POST /api/v1/payments/inquiry (FR-8). The reference is the meter, phone or
 * subscriber number the biller needs.
 */
public record BillInquiryRequest(
        @NotNull UUID customerId,
        @NotNull UUID billerId,
        @NotNull UUID serviceId,
        String customerReference,
        Map<String, String> customerInput) {
    public BillInquiryRequest {
        customerInput = customerInput == null ? Map.of() : Map.copyOf(customerInput);
    }

    @AssertTrue(message = "Provide customerReference or customerInput")
    public boolean hasCustomerInput() {
        return (customerReference != null && !customerReference.isBlank()) || !customerInput.isEmpty();
    }
}
