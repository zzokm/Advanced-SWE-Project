package com.paylink.payment.persistence;

import com.paylink.payment.domain.PaymentStatus;
import com.paylink.reconciliation.port.PaymentLookupPort;
import com.paylink.reconciliation.port.PaymentOutcome;
import com.paylink.reconciliation.port.PaymentSnapshot;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Finds payments for reconciliation by reference and by biller and Cairo day. */
@Component
@Primary
public class ReconciliationPaymentLookupAdapter implements PaymentLookupPort {

    private final PaymentJpaRepository payments;
    private final JdbcTemplate jdbc;

    public ReconciliationPaymentLookupAdapter(PaymentJpaRepository payments, JdbcTemplate jdbc) {
        this.payments = payments;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PaymentSnapshot> findByReference(String paymentReference) {
        if (paymentReference == null || paymentReference.isBlank()) {
            return Optional.empty();
        }
        return payments.findByReference(paymentReference.trim()).map(this::toSnapshot);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentSnapshot> findByBillerAndDay(String billerCode, LocalDate day) {
        if (billerCode == null || billerCode.isBlank() || day == null) {
            return List.of();
        }
        OffsetDateTime[] bounds = PaymentQueryAdapter.dayBounds(day);
        return jdbc.query(
                "select p.id, p.reference, p.state, p.bill_amount"
                        + " from payments p"
                        + " join services s on s.id = p.service_id"
                        + " join billers b on b.id = s.biller_id"
                        + " where upper(b.code) = upper(?)"
                        + " and p.created_at >= ? and p.created_at < ?"
                        + " order by p.created_at, p.reference",
                (rs, rowNum) ->
                        new PaymentSnapshot(
                                rs.getObject("id", UUID.class),
                                rs.getString("reference"),
                                outcome(PaymentStatus.valueOf(rs.getString("state"))),
                                PaymentQueryAdapter.decimal(rs.getBigDecimal("bill_amount"))),
                billerCode.trim(),
                bounds[0],
                bounds[1]);
    }

    private PaymentSnapshot toSnapshot(PaymentEntity entity) {
        return new PaymentSnapshot(
                entity.getId(),
                entity.getReference(),
                outcome(entity.getState()),
                entity.getBillAmount());
    }

    private static PaymentOutcome outcome(PaymentStatus state) {
        return switch (state) {
            case COMPLETED -> PaymentOutcome.COMPLETED;
            case FAILED, REFUNDED, REJECTED -> PaymentOutcome.FAILED;
            case UNKNOWN -> PaymentOutcome.UNKNOWN;
            default -> PaymentOutcome.IN_PROGRESS;
        };
    }
}
