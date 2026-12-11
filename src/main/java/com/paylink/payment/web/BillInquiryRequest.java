package com.paylink.payment.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

/**
 * Request body for POST /api/v1/payments/inquiry (FR-8). The reference is the meter, phone or
 * subscriber number the biller needs.
 */
public record BillInquiryRequest(
        @NotNull UUID customerId,
        @NotNull UUID billerId,
        @NotNull UUID serviceId,
        @NotBlank String customerReference) {}
