package com.paylink.accounts.service;

import java.util.UUID;

public class VerificationRequestNotFoundException extends RuntimeException {

    public VerificationRequestNotFoundException(UUID requestId) {
        super("Verification request not found: " + requestId);
    }
}
