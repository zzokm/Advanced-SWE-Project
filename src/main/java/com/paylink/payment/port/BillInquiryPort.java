package com.paylink.payment.port;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.Map;

/**
 * Asks a biller what a customer owes before paying (section 2.2 step 2, FR-8).
 *
 * <p>Implemented by the Biller Integration module. An inquiry never moves money and never creates
 * a payment. This is a separate port from {@link BillerGatewayPort} because an inquiry is a
 * read-only question with a different failure mode from sending money.
 */
public interface BillInquiryPort {

    InquiryResult inquire(UUID billerId, UUID serviceId, String customerReference);

    /** Catalog-aware overload for services with one or more named input fields. */
    default InquiryResult inquire(
            UUID billerId, UUID serviceId, String customerReference, Map<String, String> customerInput) {
        return inquire(billerId, serviceId, customerReference);
    }

    /** Either a bill amount or the reason the biller could not answer. */
    record InquiryResult(boolean available, BigDecimal billAmount, String reason) {
        public static InquiryResult success(BigDecimal billAmount) {
            return new InquiryResult(true, billAmount, null);
        }

        public static InquiryResult failure(String reason) {
            return new InquiryResult(
                    false, null, reason == null ? "Biller did not return a bill" : reason);
        }
    }
}
