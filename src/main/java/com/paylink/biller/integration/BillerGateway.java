package com.paylink.biller.integration;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;

/** Protocol-neutral port used by payment processing to talk to live billers. */
public interface BillerGateway {
    String billerCode();

    InquiryResult inquire(Map<String, String> customerInput);

    PaymentResult pay(String paymentReference, BigDecimal amount, Map<String, String> customerInput);

    PaymentStatus queryStatus(String paymentReference);

    Duration timeout();

    record InquiryResult(String billerCode, String billerReference, BigDecimal amount, String currency,
                         String description) { }

    record PaymentResult(String billerCode, String paymentReference, PaymentStatus status,
                         String externalReference, BillerFailureCode failureCode, String reason) { }

    enum PaymentStatus { ACCEPTED, COMPLETED, FAILED, UNKNOWN }
}
