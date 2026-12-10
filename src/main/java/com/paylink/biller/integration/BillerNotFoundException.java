package com.paylink.biller.integration;

public class BillerNotFoundException extends RuntimeException {
    public BillerNotFoundException(String code) {
        super("No active integration is configured for biller: " + code);
    }
}
