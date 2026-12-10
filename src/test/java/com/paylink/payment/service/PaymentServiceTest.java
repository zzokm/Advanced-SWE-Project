package com.paylink.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.HoldResult;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.payment.api.PaymentCommand;
import com.paylink.payment.api.PaymentResult;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.port.BillerGatewayPort.BillerPaymentResult;
import com.paylink.payment.port.FraudCheckPort;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PaymentServiceTest {

    private InMemoryPaymentRepository repo;
    private FakeWallet wallet;
    private FakeBillerGateway biller;
    private PaymentService service;
    private Clock clock;

    @BeforeEach
    void setUp() {
        repo = new InMemoryPaymentRepository();
        wallet = new FakeWallet();
        biller = new FakeBillerGateway();
        clock = Clock.fixed(Instant.parse("2026-12-09T10:00:00Z"), ZoneOffset.UTC);
        service = new PaymentService(
                repo,
                wallet,
                (customerId, walletId, totalAmount) -> FraudCheckPort.FraudDecision.allow(),
                (billerId, serviceId, billAmount) -> new BigDecimal("2.50"),
                biller,
                clock);
    }

    @Test
    void initiatePaymentConfirmed_holdsThenCharges() {
        wallet.available = new BigDecimal("500.00");
        biller.next = BillerPaymentResult.confirmed("EXT-1");

        PaymentResult result = service.initiate(command("idem-1", "350.00"));

        assertThat(result.status()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(result.totalAmount()).isEqualByComparingTo("352.50");
        assertThat(wallet.holdCalls.get()).isEqualTo(1);
        assertThat(wallet.chargeCalls.get()).isEqualTo(1);
        assertThat(wallet.releaseCalls.get()).isZero();
    }

    @Test
    void duplicateRequestSameIdempotencyKey_returnsOriginalWithoutSecondCharge() {
        wallet.available = new BigDecimal("500.00");
        biller.next = BillerPaymentResult.confirmed("EXT-1");
        PaymentCommand same = fixedCommand("idem-1", "350.00");

        PaymentResult first = service.initiate(same);
        PaymentResult second = service.initiate(same);

        assertThat(second.paymentId()).isEqualTo(first.paymentId());
        assertThat(second.status()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(wallet.holdCalls.get()).isEqualTo(1);
        assertThat(wallet.chargeCalls.get()).isEqualTo(1);
        assertThat(biller.submitCalls.get()).isEqualTo(1);
    }

    @Test
    void sameIdempotencyKeyDifferentPayload_conflicts() {
        wallet.available = new BigDecimal("500.00");
        biller.next = BillerPaymentResult.confirmed("EXT-1");
        service.initiate(command("idem-1", "350.00"));

        assertThatThrownBy(() -> service.initiate(command("idem-1", "360.00")))
                .isInstanceOf(IdempotencyConflictException.class);
    }

    @Test
    void billerTimeoutMovesPaymentToUnknownAndKeepsHold() {
        wallet.available = new BigDecimal("500.00");
        biller.next = BillerPaymentResult.timeout("timeout");

        PaymentResult result = service.initiate(command("idem-1", "350.00"));

        assertThat(result.status()).isEqualTo(PaymentStatus.UNKNOWN);
        assertThat(wallet.chargeCalls.get()).isZero();
        assertThat(wallet.releaseCalls.get()).isZero();
        Payment stored = repo.findById(result.paymentId()).orElseThrow();
        assertThat(stored.getNextRetryAt()).isEqualTo(OffsetDateTime.parse("2026-12-09T10:01:00Z"));
    }

    @Test
    void unknownThenConfirmedCompletesOnce() {
        wallet.available = new BigDecimal("500.00");
        biller.next = BillerPaymentResult.timeout("timeout");
        PaymentResult initial = service.initiate(command("idem-1", "350.00"));

        PaymentResult retried = service.applyBillerResult(initial.paymentId(), BillerPaymentResult.confirmed("EXT-2"));

        assertThat(retried.status()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(wallet.chargeCalls.get()).isEqualTo(1);
        assertThat(wallet.releaseCalls.get()).isZero();
    }

    @Test
    void failedPaymentReleasesHoldAndRefunds() {
        wallet.available = new BigDecimal("500.00");
        biller.next = BillerPaymentResult.refused("BILLER_DOWN");

        PaymentResult result = service.initiate(command("idem-1", "350.00"));

        assertThat(result.status()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(wallet.releaseCalls.get()).isEqualTo(1);
        assertThat(wallet.chargeCalls.get()).isZero();
    }

    @Test
    void retryUnknownBeforeDueDoesNotCallBiller() {
        wallet.available = new BigDecimal("500.00");
        biller.next = BillerPaymentResult.timeout("timeout");
        PaymentResult initial = service.initiate(command("idem-1", "350.00"));
        int callsAfterInitiate = biller.submitCalls.get();

        PaymentResult retry = service.retryUnknown(initial.paymentId());

        assertThat(retry.status()).isEqualTo(PaymentStatus.UNKNOWN);
        assertThat(biller.submitCalls.get()).isEqualTo(callsAfterInitiate);
    }

    @Test
    void schedulerRetriesADueUnknownPaymentAndCompletesIt() {
        Payment unknown = dueUnknownPayment();
        repo.save(unknown);
        biller.next = BillerPaymentResult.confirmed("EXT-RETRY");

        int processed = service.retryDueUnknown(10);

        assertThat(processed).isEqualTo(1);
        assertThat(repo.findById(unknown.getId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.COMPLETED);
        assertThat(wallet.chargeCalls.get()).isEqualTo(1);
        assertThat(biller.submitCalls.get()).isEqualTo(1);
    }

    @Test
    void schedulerLeavesAPaymentThatIsNotDueYet() {
        Payment unknown = dueUnknownPayment();
        repo.save(unknown);
        Payment notDue =
                Payment.rehydrate(
                        UUID.randomUUID(),
                        "PAY-NOT-DUE",
                        "idem-not-due",
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        null,
                        new BigDecimal("100.00"),
                        new BigDecimal("0.00"),
                        new BigDecimal("100.00"),
                        PaymentStatus.UNKNOWN,
                        null,
                        null,
                        1,
                        OffsetDateTime.now(clock).plusMinutes(5),
                        OffsetDateTime.now(clock).minusMinutes(1),
                        OffsetDateTime.now(clock).minusMinutes(1));
        repo.save(notDue);
        biller.next = BillerPaymentResult.confirmed("EXT-RETRY");

        int processed = service.retryDueUnknown(10);

        assertThat(processed).isEqualTo(1);
        assertThat(repo.findById(notDue.getId()).orElseThrow().getStatus())
                .isEqualTo(PaymentStatus.UNKNOWN);
        assertThat(biller.submitCalls.get()).isEqualTo(1);
    }

    private Payment dueUnknownPayment() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        return Payment.rehydrate(
                UUID.randomUUID(),
                "PAY-DUE",
                "idem-due",
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                new BigDecimal("100.00"),
                new BigDecimal("0.00"),
                new BigDecimal("100.00"),
                PaymentStatus.UNKNOWN,
                null,
                null,
                1,
                now.minusMinutes(1),
                now.minusMinutes(5),
                now.minusMinutes(5));
    }

    private PaymentCommand command(String key, String amount) {
        return new PaymentCommand(
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BigDecimal(amount),
                key,
                null);
    }

    private PaymentCommand fixedCommand(String key, String amount) {
        return new PaymentCommand(
                UUID.fromString("00000000-0000-0000-0000-000000000001"),
                UUID.fromString("00000000-0000-0000-0000-000000000002"),
                UUID.fromString("00000000-0000-0000-0000-000000000003"),
                UUID.fromString("00000000-0000-0000-0000-000000000004"),
                new BigDecimal(amount),
                key,
                null);
    }

    private static final class InMemoryPaymentRepository implements PaymentRepositoryPort {
        private final Map<UUID, Payment> byId = new HashMap<>();
        private final Map<String, UUID> byKey = new HashMap<>();

        @Override
        public Optional<Payment> findByIdempotencyKey(String idempotencyKey) {
            UUID id = byKey.get(idempotencyKey);
            return id == null ? Optional.empty() : Optional.ofNullable(byId.get(id));
        }

        @Override
        public Optional<Payment> findById(UUID paymentId) {
            return Optional.ofNullable(byId.get(paymentId));
        }

        @Override
        public Payment save(Payment payment) {
            byId.put(payment.getId(), payment);
            byKey.put(payment.getIdempotencyKey(), payment.getId());
            return payment;
        }

        @Override
        public List<Payment> findDueUnknown(OffsetDateTime now, int limit) {
            return byId.values().stream()
                    .filter(payment -> payment.getStatus() == PaymentStatus.UNKNOWN)
                    .filter(
                            payment ->
                                    payment.getNextRetryAt() != null
                                            && !payment.getNextRetryAt().isAfter(now))
                    .limit(limit)
                    .toList();
        }

        @Override
        public long countByCustomerSince(UUID customerId, OffsetDateTime since) {
            return byId.values().stream()
                    .filter(payment -> customerId.equals(payment.getCustomerId()))
                    .filter(payment -> payment.getCreatedAt().isAfter(since))
                    .count();
        }
    }

    private static final class FakeWallet implements WalletOperations {
        BigDecimal available = BigDecimal.ZERO;
        AtomicInteger holdCalls = new AtomicInteger();
        AtomicInteger releaseCalls = new AtomicInteger();
        AtomicInteger chargeCalls = new AtomicInteger();

        @Override
        public Balances getBalances(UUID walletId) {
            return new Balances(available, BigDecimal.ZERO);
        }

        @Override
        public void credit(UUID walletId, BigDecimal amount, String entryType, String correlationId) {
            available = available.add(amount);
        }

        @Override
        public HoldResult hold(UUID walletId, UUID paymentId, BigDecimal amount) {
            holdCalls.incrementAndGet();
            if (available.compareTo(amount) < 0) {
                return HoldResult.INSUFFICIENT_FUNDS;
            }
            available = available.subtract(amount);
            return HoldResult.HELD;
        }

        @Override
        public void release(UUID paymentId) {
            releaseCalls.incrementAndGet();
        }

        @Override
        public void charge(UUID paymentId) {
            chargeCalls.incrementAndGet();
        }
    }

    private static final class FakeBillerGateway implements BillerGatewayPort {
        BillerPaymentResult next = BillerPaymentResult.confirmed("EXT");
        AtomicInteger submitCalls = new AtomicInteger();

        @Override
        public BillerPaymentResult submitPayment(UUID billerId, String reference, BigDecimal amount) {
            submitCalls.incrementAndGet();
            return next;
        }
    }
}
