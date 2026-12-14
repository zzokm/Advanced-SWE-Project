package com.paylink.biller.integration;

/** Stable provider-neutral failure codes and customer-safe explanations. */
public enum BillerFailureCode {
    BILLER_REFUSED("The biller declined this payment."),
    BILLER_ERROR("The biller returned an error; your payment is being checked."),
    BILLER_TIMEOUT("The biller did not respond; your payment is being checked."),
    INVALID_BILLER_RESPONSE("The biller response could not be confirmed; your payment is being checked.");

    private final String customerMessage;

    BillerFailureCode(String customerMessage) {
        this.customerMessage = customerMessage;
    }

    public String customerMessage() {
        return customerMessage;
    }
}
