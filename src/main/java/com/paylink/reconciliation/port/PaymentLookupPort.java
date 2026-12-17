package com.paylink.reconciliation.port;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Finds payments for the comparison. Provided by the Payment module. */
public interface PaymentLookupPort {

    Optional<PaymentSnapshot> findByReference(String paymentReference);

    /** Payments of a biller started on an Africa/Cairo calendar day. */
    List<PaymentSnapshot> findByBillerAndDay(String billerCode, LocalDate day);
}
