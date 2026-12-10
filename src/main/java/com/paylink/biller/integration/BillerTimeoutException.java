package com.paylink.biller.integration;

public class BillerTimeoutException extends RuntimeException {
    public BillerTimeoutException(String billerCode, Throwable cause) {
        super("Biller request timed out: " + billerCode, cause);
    }
}
