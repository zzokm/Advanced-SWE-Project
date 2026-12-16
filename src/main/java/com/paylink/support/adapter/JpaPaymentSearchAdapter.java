package com.paylink.support.adapter;

import com.paylink.payment.persistence.PaymentEntity;
import com.paylink.payment.persistence.PaymentJpaRepository;
import com.paylink.support.port.PaymentDetail;
import com.paylink.support.port.PaymentSearchPort;
import java.util.Optional;
import org.springframework.stereotype.Component;

/** Reads payment details by reference from the Payment module. */
@Component
public class JpaPaymentSearchAdapter implements PaymentSearchPort {

    private final PaymentJpaRepository payments;

    public JpaPaymentSearchAdapter(PaymentJpaRepository payments) {
        this.payments = payments;
    }

    @Override
    public Optional<PaymentDetail> findByReference(String paymentReference) {
        return payments.findByReference(paymentReference).map(JpaPaymentSearchAdapter::toDetail);
    }

    private static PaymentDetail toDetail(PaymentEntity e) {
        return new PaymentDetail(
                e.getId(),
                e.getReference(),
                e.getCustomerId(),
                e.getBillerId(),
                e.getServiceId(),
                e.getBillAmount().toPlainString(),
                e.getFeeAmount().toPlainString(),
                e.getTotalAmount().toPlainString(),
                e.getState().name(),
                e.getFailureCode(),
                e.getFailureReason(),
                e.getRetryCount(),
                e.getCreatedAt(),
                e.getUpdatedAt());
    }
}
