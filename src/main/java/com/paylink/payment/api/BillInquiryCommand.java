package com.paylink.payment.api;

import java.util.UUID;

/** Input for a bill inquiry (FR-8). An inquiry never creates a payment. */
public record BillInquiryCommand(
        UUID customerId, UUID billerId, UUID serviceId, String customerReference) {}
