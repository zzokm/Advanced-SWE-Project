package com.paylink.payment.port;

import com.paylink.payment.domain.Payment;

/** Told once when a payment becomes COMPLETED. */
public interface PaymentCompletionListener {

    void onCompleted(Payment payment);
}
