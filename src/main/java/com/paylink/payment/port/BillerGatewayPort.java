package com.paylink.payment.port;

import java.math.BigDecimal;
import java.util.UUID;

/** Biller integration contract used by payment processing (implemented by Biller Integration module). */
public interface BillerGatewayPort {

    BillerPaymentResult submitPayment(UUID billerId, String reference, BigDecimal amount);

    enum BillerPaymentStatus {
        CONFIRMED,
        REFUSED,
        TIMEOUT
    }

    record BillerPaymentResult(BillerPaymentStatus status, String externalReference, String reason) {
        public static BillerPaymentResult confirmed(String externalReference) {
            return new BillerPaymentResult(BillerPaymentStatus.CONFIRMED, externalReference, null);
        }

        public static BillerPaymentResult refused(String reason) {
            return new BillerPaymentResult(BillerPaymentStatus.REFUSED, null, reason);
        }

        public static BillerPaymentResult timeout(String reason) {
            return new BillerPaymentResult(BillerPaymentStatus.TIMEOUT, null, reason);
        }
    }
}
