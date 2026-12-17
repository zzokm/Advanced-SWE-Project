package com.paylink.payment.persistence;

import com.paylink.support.port.PaymentDetail;
import com.paylink.support.port.PaymentSearchPort;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Read-only payment lookup for Support (FR-20). Day boundaries use Africa/Cairo. */
@Component
@Primary
public class PaymentQueryAdapter implements PaymentSearchPort {

    static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    private final PaymentJpaRepository payments;

    public PaymentQueryAdapter(PaymentJpaRepository payments) {
        this.payments = payments;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PaymentDetail> findByReference(String paymentReference) {
        if (paymentReference == null || paymentReference.isBlank()) {
            return Optional.empty();
        }
        return payments.findByReference(paymentReference.trim()).map(this::toDetail);
    }

    private PaymentDetail toDetail(PaymentEntity entity) {
        return new PaymentDetail(
                entity.getId(),
                entity.getReference(),
                entity.getCustomerId(),
                entity.getBillerId(),
                entity.getServiceId(),
                money(entity.getBillAmount()),
                money(entity.getFeeAmount()),
                money(entity.getTotalAmount()),
                entity.getState().name(),
                entity.getFailureCode(),
                entity.getFailureReason(),
                entity.getRetryCount(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    static OffsetDateTime[] dayBounds(LocalDate day) {
        return new OffsetDateTime[] {
            day.atStartOfDay(CAIRO).toOffsetDateTime(),
            day.plusDays(1).atStartOfDay(CAIRO).toOffsetDateTime()
        };
    }

    static BigDecimal decimal(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    static String money(BigDecimal value) {
        return decimal(value).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
