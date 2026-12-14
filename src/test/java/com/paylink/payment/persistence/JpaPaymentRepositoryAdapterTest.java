package com.paylink.payment.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import(JpaPaymentRepositoryAdapter.class)
class JpaPaymentRepositoryAdapterTest {

    private static final UUID PAYMENT_ID =
            UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");

    @Autowired PaymentRepositoryPort payments;

    @Test
    void savedPaymentCanBeFoundByKeyAndRestoredInItsCurrentState() {
        Payment payment = payment();

        payments.save(payment);
        payment.transitionTo(PaymentStatus.FUNDS_HELD, "Funds held");
        payment.transitionTo(PaymentStatus.SENT_TO_BILLER, "Sent");
        payment.transitionTo(PaymentStatus.UNKNOWN, "Timeout");
        payment.scheduleRetry(OffsetDateTime.parse("2026-12-10T10:01:00Z"));
        payments.save(payment);

        Payment byKey = payments.findByIdempotencyKey("idem-1").orElseThrow();
        Payment byId = payments.findById(PAYMENT_ID).orElseThrow();

        assertThat(byKey.getId()).isEqualTo(PAYMENT_ID);
        assertThat(byKey.getStatus()).isEqualTo(PaymentStatus.UNKNOWN);
        assertThat(byKey.getBillAmount()).isEqualByComparingTo("100.00");
        assertThat(byKey.getFeeAmount()).isEqualByComparingTo("0.00");
        assertThat(byKey.getTotalAmount()).isEqualByComparingTo("100.00");
        assertThat(byKey.getCustomerInput()).containsEntry("meterNumber", "123456");
        assertThat(byKey.getRetryCount()).isEqualTo(1);
        assertThat(byKey.getNextRetryAt())
                .isEqualTo(OffsetDateTime.parse("2026-12-10T10:01:00Z"));
        assertThat(byId.getStatus()).isEqualTo(PaymentStatus.UNKNOWN);

        assertThat(payments.findDueUnknown(OffsetDateTime.parse("2026-12-10T10:02:00Z"), 10))
                .extracting(Payment::getId)
                .containsExactly(PAYMENT_ID);
        assertThat(payments.findDueUnknown(OffsetDateTime.parse("2026-12-10T10:00:00Z"), 10))
                .isEmpty();
        assertThat(
                        payments.countByCustomerSince(
                                UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"),
                                OffsetDateTime.parse("2026-12-10T09:59:00Z")))
                .isEqualTo(1);
        assertThat(
                        payments.countByCustomerSince(
                                UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"),
                                OffsetDateTime.parse("2026-12-10T10:00:01Z")))
                .isZero();
    }

    @Test
    void storesFailureCodeAndReasonAfterTheHeldFundsAreReturned() {
        Payment payment = payment();
        payment.transitionTo(PaymentStatus.FUNDS_HELD, "Funds held");
        payment.transitionTo(PaymentStatus.SENT_TO_BILLER, "Submitted");
        payment.setFailureCode("BILLER_REFUSED");
        payment.transitionTo(PaymentStatus.FAILED, "The biller declined this payment.");
        payment.transitionTo(PaymentStatus.REFUNDED, "Hold released");

        payments.save(payment);

        Payment reloaded = payments.findById(PAYMENT_ID).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(reloaded.getFailureCode()).isEqualTo("BILLER_REFUSED");
        assertThat(reloaded.getFailureReason()).isEqualTo("The biller declined this payment.");
    }

    private Payment payment() {
        return new Payment(
                PAYMENT_ID,
                "PAY-1",
                "idem-1",
                UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"),
                UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc"),
                UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd"),
                UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee"),
                null,
                new BigDecimal("100.00"),
                new BigDecimal("0.00"),
                new BigDecimal("100.00"),
                PaymentStatus.INITIATED,
                OffsetDateTime.parse("2026-12-10T10:00:00Z"),
                Map.of("meterNumber", "123456"));
    }
}
