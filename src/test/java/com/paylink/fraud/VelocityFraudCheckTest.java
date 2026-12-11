package com.paylink.fraud;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.paylink.fraud.persistence.AccountBlockEntity;
import com.paylink.fraud.persistence.AccountBlockRepository;
import com.paylink.payment.port.FraudCheckPort.FraudDecision;
import com.paylink.payment.port.FraudContext;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class VelocityFraudCheckTest {

    private static final UUID CUSTOMER = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001");
    private static final UUID WALLET = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000002");
    private static final UUID PAYMENT = UUID.fromString("cccccccc-0000-0000-0000-000000000003");
    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-12-10T10:00:00Z"), ZoneOffset.UTC);

    private final PaymentRepositoryPort payments = mock(PaymentRepositoryPort.class);
    private final AccountBlockRepository blocks = mock(AccountBlockRepository.class);

    private final VelocityFraudCheck check =
            new VelocityFraudCheck(payments, blocks, CLOCK, 5, 60, 10);

    @Test
    void fivePaymentsInTheWindowAreAllowed() {
        when(blocks.findById(CUSTOMER)).thenReturn(Optional.empty());
        when(payments.countByCustomerSince(CUSTOMER, windowStart())).thenReturn(5L);

        FraudDecision decision = check.evaluate(context("100.00"));

        assertThat(decision.allowed()).isTrue();
        verify(blocks, never()).save(any(AccountBlockEntity.class));
    }

    @Test
    void theSixthPaymentIsRejectedAndTheAccountIsBlockedForTenMinutes() {
        when(blocks.findById(CUSTOMER)).thenReturn(Optional.empty());
        when(payments.countByCustomerSince(CUSTOMER, windowStart())).thenReturn(6L);

        FraudDecision decision = check.evaluate(context("100.00"));

        assertThat(decision.allowed()).isFalse();
        assertThat(decision.reason()).contains("Too many payments in a short time");

        ArgumentCaptor<AccountBlockEntity> saved = ArgumentCaptor.forClass(AccountBlockEntity.class);
        verify(blocks).save(saved.capture());
        assertThat(saved.getValue().getBlockedUntil())
                .isEqualTo(OffsetDateTime.parse("2026-12-10T10:10:00Z"));
    }

    @Test
    void anActiveBlockRejectsBeforeCountingNewPayments() {
        when(blocks.findById(CUSTOMER))
                .thenReturn(
                        Optional.of(
                                new AccountBlockEntity(
                                        CUSTOMER,
                                        OffsetDateTime.parse("2026-12-10T10:05:00Z"),
                                        "More than 5 payments in 60 seconds (FR-19)")));

        FraudDecision decision = check.evaluate(context("100.00"));

        assertThat(decision.allowed()).isFalse();
        assertThat(decision.reason()).contains("blocked until");
        verifyNoInteractions(payments);
    }

    @Test
    void anExpiredBlockIsRemovedAndPaymentsAreAllowedAgain() {
        AccountBlockEntity expired =
                new AccountBlockEntity(
                        CUSTOMER,
                        OffsetDateTime.parse("2026-12-10T09:59:00Z"),
                        "More than 5 payments in 60 seconds (FR-19)");
        when(blocks.findById(CUSTOMER)).thenReturn(Optional.of(expired));
        when(payments.countByCustomerSince(CUSTOMER, windowStart())).thenReturn(0L);

        FraudDecision decision = check.evaluate(context("100.00"));

        assertThat(decision.allowed()).isTrue();
        verify(blocks).delete(expired);
    }

    private OffsetDateTime windowStart() {
        return OffsetDateTime.parse("2026-12-10T09:59:00Z");
    }

    private FraudContext context(String amount) {
        BigDecimal value = new BigDecimal(amount);
        return new FraudContext(CUSTOMER, WALLET, PAYMENT, value, value);
    }
}
