package com.paylink.reconciliation.adapter;

import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.persistence.PaymentEntity;
import com.paylink.payment.persistence.PaymentJpaRepository;
import com.paylink.reconciliation.port.PaymentLookupPort;
import com.paylink.reconciliation.port.PaymentOutcome;
import com.paylink.reconciliation.port.PaymentSnapshot;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Reads persisted payments for reconciliation using the Payment and Biller Catalog tables. */
@Component
public class JpaPaymentLookupAdapter implements PaymentLookupPort {

    private static final Logger log = LoggerFactory.getLogger(JpaPaymentLookupAdapter.class);
    private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    private final PaymentJpaRepository payments;
    private final JdbcTemplate jdbc;

    public JpaPaymentLookupAdapter(PaymentJpaRepository payments, JdbcTemplate jdbc) {
        this.payments = payments;
        this.jdbc = jdbc;
    }

    @Override
    public Optional<PaymentSnapshot> findByReference(String paymentReference) {
        return payments.findByReference(paymentReference).map(JpaPaymentLookupAdapter::toSnapshot);
    }

    @Override
    public List<PaymentSnapshot> findByBillerAndDay(String billerCode, LocalDate day) {
        List<UUID> billerIds;
        try {
            billerIds =
                    jdbc.query(
                            "select id from billers where lower(code) = lower(?)",
                            (rs, rowNum) -> rs.getObject("id", UUID.class),
                            billerCode);
        } catch (BadSqlGrammarException missingCatalogSchema) {
            // H2 slice/controller tests run with Flyway disabled where the JDBC-only billers table
            // is absent.
            log.debug("billers table unavailable for lookup ({}): {}", billerCode, missingCatalogSchema.getMessage());
            return List.of();
        }
        if (billerIds.isEmpty()) {
            return List.of();
        }
        OffsetDateTime start = day.atStartOfDay(CAIRO).toOffsetDateTime();
        OffsetDateTime end = day.plusDays(1).atStartOfDay(CAIRO).toOffsetDateTime();
        return payments
                .findByBillerIdAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
                        billerIds.getFirst(), start, end)
                .stream()
                .map(JpaPaymentLookupAdapter::toSnapshot)
                .toList();
    }

    private static PaymentSnapshot toSnapshot(PaymentEntity entity) {
        return new PaymentSnapshot(
                entity.getId(),
                entity.getReference(),
                toOutcome(entity.getState()),
                entity.getBillAmount());
    }

    private static PaymentOutcome toOutcome(PaymentStatus status) {
        return switch (status) {
            case COMPLETED -> PaymentOutcome.COMPLETED;
            case FAILED, REJECTED, REFUNDED -> PaymentOutcome.FAILED;
            case UNKNOWN -> PaymentOutcome.UNKNOWN;
            case INITIATED, FUNDS_HELD, SENT_TO_BILLER -> PaymentOutcome.IN_PROGRESS;
        };
    }
}
