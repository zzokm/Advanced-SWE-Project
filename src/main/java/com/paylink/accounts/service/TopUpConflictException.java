package com.paylink.accounts.service;

/** A top-up reference was reused with a different amount. */
public class TopUpConflictException extends RuntimeException {

    public TopUpConflictException(String message) {
        super(message);
    }
}
