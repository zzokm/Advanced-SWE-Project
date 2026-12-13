package com.paylink.payment.api;

import com.paylink.payment.domain.PaymentStatus;
import java.math.BigDecimal;
import java.util.UUID;

public record PaymentResult(
        UUID paymentId,
        String reference,
        PaymentStatus status,
        BigDecimal billAmount,
        BigDecimal feeAmount,
        BigDecimal totalAmount,
        String message,
        String failureCode,
        String failureReason) {
    public PaymentResult(
            UUID paymentId,
            String reference,
            PaymentStatus status,
            BigDecimal billAmount,
            BigDecimal feeAmount,
            BigDecimal totalAmount,
            String message) {
        this(paymentId, reference, status, billAmount, feeAmount, totalAmount, message, null, null);
    }
}
