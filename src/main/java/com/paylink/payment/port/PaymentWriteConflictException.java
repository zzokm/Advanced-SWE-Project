package com.paylink.payment.port;

/** A database write lost a uniqueness race (for example two requests used the same key). */
public class PaymentWriteConflictException extends RuntimeException {

    public PaymentWriteConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
