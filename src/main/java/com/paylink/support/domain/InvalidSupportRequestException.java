package com.paylink.support.domain;

/** A support request that cannot be accepted, for example a block without a reason. */
public class InvalidSupportRequestException extends RuntimeException {

    public InvalidSupportRequestException(String message) {
        super(message);
    }
}
