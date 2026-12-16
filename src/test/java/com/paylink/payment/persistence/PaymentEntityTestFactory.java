package com.paylink.payment.persistence;

public final class PaymentEntityTestFactory {

    private PaymentEntityTestFactory() {}

    public static PaymentEntity create() {
        return new PaymentEntity();
    }
}
