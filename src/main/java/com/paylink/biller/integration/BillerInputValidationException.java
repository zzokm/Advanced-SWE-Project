package com.paylink.biller.integration;

/** Safe validation error that names a catalog field but never echoes the submitted value. */
public class BillerInputValidationException extends RuntimeException {
    public BillerInputValidationException(String message) {
        super(message);
    }
}
