package com.paylink.support.domain;

import java.util.UUID;

/** The account is already in the requested status (FR-21, criterion 6). */
public class AccountStatusConflictException extends RuntimeException {

    public AccountStatusConflictException(UUID customerId, String status) {
        super("Account " + customerId + " is already " + status);
    }
}
