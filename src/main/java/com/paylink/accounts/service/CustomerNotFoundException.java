package com.paylink.accounts.service;

import java.util.UUID;

public class CustomerNotFoundException extends RuntimeException {

    public CustomerNotFoundException(UUID customerId) {
        super("Customer not found: " + customerId);
    }

    public CustomerNotFoundException(String message, boolean directMessage) {
        super(directMessage ? message : "Customer not found: " + message);
    }
}
