package com.paylink.support.port;

import java.util.Optional;

/** Finds one payment by its reference. Provided by the Payment module. */
public interface PaymentSearchPort {

    Optional<PaymentDetail> findByReference(String paymentReference);
}
