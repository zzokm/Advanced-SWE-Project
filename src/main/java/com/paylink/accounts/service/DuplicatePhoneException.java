package com.paylink.accounts.service;

public class DuplicatePhoneException extends RuntimeException {

    public DuplicatePhoneException(String phone) {
        super("A customer with this phone number already exists: " + phone);
    }
}
