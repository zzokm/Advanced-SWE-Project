package com.paylink.accounts.service;

public class AlreadyVerifiedException extends RuntimeException {

    public AlreadyVerifiedException() {
        super("The customer is already verified");
    }
}
