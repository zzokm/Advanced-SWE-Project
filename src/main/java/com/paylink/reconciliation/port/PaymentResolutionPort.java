package com.paylink.reconciliation.port;

import java.util.UUID;

/** Settles an Unknown payment once the biller's file shows what happened. */
public interface PaymentResolutionPort {

    void confirmUnknownAsCompleted(UUID paymentId, String billerReference);

    void failUnknown(UUID paymentId, String reason);
}
