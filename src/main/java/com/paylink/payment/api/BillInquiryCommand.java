package com.paylink.payment.api;

import java.util.UUID;
import java.util.Map;

/** Input for a bill inquiry (FR-8). An inquiry never creates a payment. */
public record BillInquiryCommand(
        UUID customerId, UUID billerId, UUID serviceId, String customerReference, Map<String, String> customerInput) {
    public BillInquiryCommand(UUID customerId, UUID billerId, UUID serviceId, String customerReference) {
        this(customerId, billerId, serviceId, customerReference, Map.of());
    }

    public BillInquiryCommand {
        customerInput = customerInput == null ? Map.of() : Map.copyOf(customerInput);
    }
}
