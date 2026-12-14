package com.paylink.biller.integration;

public class BillerTimeoutException extends RuntimeException {
    public BillerTimeoutException(String billerCode, Throwable cause) {
        super(BillerFailureCode.BILLER_TIMEOUT.customerMessage(), cause);
    }

    public BillerFailureCode failureCode() { return BillerFailureCode.BILLER_TIMEOUT; }
}
