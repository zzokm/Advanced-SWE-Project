package com.paylink.biller.integration;

/** Provider failure represented without exposing provider-specific error text to customers. */
public class BillerGatewayException extends RuntimeException {
    private final BillerFailureCode failureCode;

    public BillerGatewayException(BillerFailureCode failureCode, String billerCode, Throwable cause) {
        super(failureCode.customerMessage(), cause);
        this.failureCode = failureCode;
    }

    public BillerFailureCode failureCode() {
        return failureCode;
    }
}
