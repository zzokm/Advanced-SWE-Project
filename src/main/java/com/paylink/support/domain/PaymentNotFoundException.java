package com.paylink.support.domain;

/** Thrown when support searches for a payment reference that does not exist (mapped to HTTP 404). */
public class PaymentNotFoundException extends RuntimeException {

    public PaymentNotFoundException(String reference) {
        super("Payment not found: " + reference);
    }
}
