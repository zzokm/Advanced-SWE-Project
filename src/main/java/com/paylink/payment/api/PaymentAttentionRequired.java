package com.paylink.payment.api;

import java.util.UUID;

public record PaymentAttentionRequired(UUID paymentId, UUID customerId, String reference, boolean pending) {}
