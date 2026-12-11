package com.paylink.payment.api;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * What the customer sees before paying (FR-8): the bill, the fee and the total, plus what is left
 * of the daily limit after this bill.
 */
public record BillInquiryResult(
        UUID billerId,
        UUID serviceId,
        String customerReference,
        BigDecimal billAmount,
        BigDecimal feeAmount,
        BigDecimal totalAmount,
        BigDecimal remainingDailyLimit) {}
