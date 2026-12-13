package com.paylink.payment.port;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.Map;

/** Biller integration contract used by payment processing (implemented by Biller Integration module). */
public interface BillerGatewayPort {

    BillerPaymentResult submitPayment(UUID billerId, String reference, BigDecimal amount);

    /** Compatibility overload for biller integrations that need the catalog service and input map. */
    default BillerPaymentResult submitPayment(
            UUID billerId, UUID serviceId, String reference, BigDecimal amount, Map<String, String> customerInput) {
        return submitPayment(billerId, reference, amount);
    }

    /** Validate service metadata and customer input before the payment is persisted or held. */
    default void validatePayment(UUID billerId, UUID serviceId, BigDecimal amount, Map<String, String> customerInput) { }

    /** Query an existing biller outcome without submitting a second payment. */
    default BillerPaymentResult queryStatus(UUID billerId, String reference) {
        return BillerPaymentResult.timeout("Status query is not configured for this biller");
    }

    enum BillerPaymentStatus {
        CONFIRMED,
        REFUSED,
        TIMEOUT
    }

    record BillerPaymentResult(BillerPaymentStatus status, String externalReference, String reason, String failureCode) {
        public BillerPaymentResult(BillerPaymentStatus status, String externalReference, String reason) {
            this(status, externalReference, reason, null);
        }

        public static BillerPaymentResult confirmed(String externalReference) {
            return new BillerPaymentResult(BillerPaymentStatus.CONFIRMED, externalReference, null, null);
        }

        public static BillerPaymentResult refused(String reason) {
            return new BillerPaymentResult(BillerPaymentStatus.REFUSED, null, reason, null);
        }

        public static BillerPaymentResult refused(String failureCode, String reason) {
            return new BillerPaymentResult(BillerPaymentStatus.REFUSED, null, reason, failureCode);
        }

        public static BillerPaymentResult timeout(String reason) {
            return new BillerPaymentResult(BillerPaymentStatus.TIMEOUT, null, reason, null);
        }

        public static BillerPaymentResult timeout(String failureCode, String reason) {
            return new BillerPaymentResult(BillerPaymentStatus.TIMEOUT, null, reason, failureCode);
        }
    }
}
