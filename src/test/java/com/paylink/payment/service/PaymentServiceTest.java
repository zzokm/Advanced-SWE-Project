package com.paylink.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.accounts.api.Balances;
import com.paylink.accounts.api.HoldResult;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.common.events.EventEnvelope;
import com.paylink.common.events.EventNames;
import com.paylink.common.events.EventPublisher;
import com.paylink.common.events.PaymentCompletedPayload;
import com.paylink.common.events.PaymentFailedPayload;
import com.paylink.payment.api.BillInquiryCommand;
import com.paylink.payment.api.BillInquiryResult;
import com.paylink.payment.api.PaymentCommand;
import com.paylink.payment.api.PaymentResult;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.BillInquiryPort;
import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.port.BillerGatewayPort.BillerPaymentResult;
import com.paylink.payment.port.FraudCheckPort;
import com.paylink.payment.port.PaymentLimitPort;
import com.paylink.payment.port.PaymentLimitPort.LimitCheck;
import com.paylink.payment.port.PaymentRepositoryPort;
import com.paylink.payment.port.PaymentResolution;
import com.paylink.payment.port.PaymentTransitionRecorder;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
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
    private FakeInquiry inquiry;
    private FakeLimits limits;
    private List<EventEnvelope<?>> publishedEvents;
    private List<PaymentStatus> recordedTransitions;
    private PaymentService service;
    private Clock clock;

    @BeforeEach
    void setUp() {
        repo = new InMemoryPaymentRepository();
        wallet = new FakeWallet();
        biller = new FakeBillerGateway();
        inquiry = new FakeInquiry();
        limits = new FakeLimits();
        publishedEvents = new ArrayList<>();
        recordedTransitions = new ArrayList<>();
        clock = Clock.fixed(Instant.parse("2026-12-09T10:00:00Z"), ZoneOffset.UTC);
        EventPublisher events = publishedEvents::add;
        PaymentTransitionRecorder transitions =
                (paymentId, from, to, reason, occurredAt) -> recordedTransitions.add(to);
        service = new PaymentService(
                repo,
                wallet,
                context ->
                        limits.violation(
                                        new LimitCheck(
                                                context.customerId(),
                                                context.paymentId(),
                                                context.billAmount(),
                                                context.totalAmount()))
                                .map(FraudCheckPort.FraudDecision::block)
                                .orElseGet(FraudCheckPort.FraudDecision::allow),
                (billerId, serviceId, billAmount) -> new BigDecimal("2.50"),
                biller,
                inquiry,
                limits,
                clock,
                events,
                transitions);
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
        assertThat(biller.lastAmount).isEqualByComparingTo("350.00");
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
        assertThat(result.failureCode()).isEqualTo("BILLER_TIMEOUT");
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
    void sendsConfiguredCustomerInputToTheBillerAdapter() {
        wallet.available = new BigDecimal("500.00");
        PaymentCommand base = fixedCommand("idem-input", "100.00");
        PaymentCommand command = new PaymentCommand(base.customerId(), base.walletId(), base.billerId(),
                base.serviceId(), base.billAmount(), base.idempotencyKey(), base.agentId(),
                Map.of("meterNumber", "123456"));

        service.initiate(command);

        assertThat(biller.lastInput).containsEntry("meterNumber", "123456");
    }

    @Test
    void rejectsInvalidCatalogInputBeforeCreatingPaymentOrHoldingFunds() {
        wallet.available = new BigDecimal("500.00");
        biller.validationFailure = new IllegalArgumentException("invalid input");

        assertThatThrownBy(() -> service.initiate(fixedCommand("idem-invalid-input", "100.00")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("invalid input");

        assertThat(wallet.holdCalls.get()).isZero();
        assertThat(repo.findByIdempotencyKey("idem-invalid-input")).isEmpty();
    }

    @Test
    void failedPaymentReleasesHoldAndRefunds() {
        wallet.available = new BigDecimal("500.00");
        biller.next = BillerPaymentResult.refused("BILLER_DOWN");

        PaymentResult result = service.initiate(command("idem-1", "350.00"));

        assertThat(result.status()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(result.failureCode()).isEqualTo("BILLER_REFUSED");
        assertThat(result.failureReason()).isEqualTo("The biller declined this payment.");
        assertThat(result.message()).contains("funds have been returned");
        assertThat(wallet.releaseCalls.get()).isEqualTo(1);
        assertThat(wallet.chargeCalls.get()).isZero();
        assertThat(publishedEvents).hasSize(1);
        assertThat(publishedEvents.getFirst().eventName()).isEqualTo(EventNames.PAYMENT_FAILED);
        PaymentFailedPayload payload = (PaymentFailedPayload) publishedEvents.getFirst().payload();
        assertThat(payload.failureCode()).isEqualTo("BILLER_REFUSED");
        assertThat(payload.failureReason()).isEqualTo("The biller declined this payment.");
        assertThat(payload.resolvedBy()).isEqualTo("SYNC");
        assertThat(recordedTransitions)
                .containsExactly(
                        PaymentStatus.INITIATED,
                        PaymentStatus.FUNDS_HELD,
                        PaymentStatus.SENT_TO_BILLER,
                        PaymentStatus.FAILED,
                        PaymentStatus.REFUNDED);
    }

    @Test
    void completedPaymentPublishesPaymentCompletedEventWithResolution() {
        wallet.available = new BigDecimal("500.00");
        biller.next = BillerPaymentResult.timeout("timeout");
        PaymentResult initial = service.initiate(command("idem-evt", "350.00"));
        assertThat(publishedEvents).isEmpty();

        service.applyBillerResult(
                initial.paymentId(),
                BillerPaymentResult.confirmed("EXT-RECON"),
                PaymentResolution.RECONCILIATION);

        assertThat(publishedEvents).hasSize(1);
        assertThat(publishedEvents.getFirst().eventName()).isEqualTo(EventNames.PAYMENT_COMPLETED);
        PaymentCompletedPayload payload =
                (PaymentCompletedPayload) publishedEvents.getFirst().payload();
        assertThat(payload.paymentId()).isEqualTo(initial.paymentId());
        assertThat(payload.billerReference()).isEqualTo("EXT-RECON");
        assertThat(payload.resolvedBy()).isEqualTo("RECONCILIATION");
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
        assertThat(biller.submitCalls.get()).isZero();
        assertThat(biller.queryCalls.get()).isEqualTo(1);
    }

    @Test
    void retryingAnUnknownPaymentQueriesStatusInsteadOfResubmitting() {
        Payment unknown =
                Payment.rehydrate(
                        UUID.randomUUID(),
                        "PAY-RETRY-STATUS",
                        "idem-retry-status",
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        null,
                        new BigDecimal("350.00"),
                        new BigDecimal("2.50"),
                        new BigDecimal("352.50"),
                        PaymentStatus.UNKNOWN,
                        null,
                        null,
                        1,
                        OffsetDateTime.now(clock).minusMinutes(1),
                        OffsetDateTime.now(clock).minusMinutes(5),
                        OffsetDateTime.now(clock).minusMinutes(5));
        repo.save(unknown);
        biller.next = BillerPaymentResult.confirmed("EXT-RETRY");

        PaymentResult result = service.retryUnknown(unknown.getId());

        assertThat(result.status()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(biller.submitCalls.get()).isZero();
        assertThat(biller.queryCalls.get()).isEqualTo(1);
        assertThat(biller.lastQueriedReference).isEqualTo("PAY-RETRY-STATUS");
        assertThat(publishedEvents).hasSize(1);
        assertThat(publishedEvents.getFirst().eventName()).isEqualTo(EventNames.PAYMENT_COMPLETED);
        PaymentCompletedPayload payload =
                (PaymentCompletedPayload) publishedEvents.getFirst().payload();
        assertThat(payload.resolvedBy()).isEqualTo("RETRY");
    }

    @Test
    void retryingAnUnknownPaymentThatTheBillerRefusedRefundsAndPublishesFailed() {
        Payment unknown = dueUnknownPayment();
        repo.save(unknown);
        biller.next = BillerPaymentResult.refused("BILLER_REFUSED", "Declined on status query");

        PaymentResult result = service.retryUnknown(unknown.getId());

        assertThat(result.status()).isEqualTo(PaymentStatus.REFUNDED);
        assertThat(wallet.releaseCalls.get()).isEqualTo(1);
        assertThat(biller.submitCalls.get()).isZero();
        assertThat(publishedEvents).hasSize(1);
        assertThat(publishedEvents.getFirst().eventName()).isEqualTo(EventNames.PAYMENT_FAILED);
        PaymentFailedPayload payload = (PaymentFailedPayload) publishedEvents.getFirst().payload();
        assertThat(payload.resolvedBy()).isEqualTo("RETRY");
        assertThat(payload.failureCode()).isEqualTo("BILLER_REFUSED");
    }

    @Test
    void retryingAnUnknownPaymentThatIsStillUnansweredSchedulesTheNextRetry() {
        Payment unknown = dueUnknownPayment();
        repo.save(unknown);
        int retriesBefore = unknown.getRetryCount();
        biller.next = BillerPaymentResult.timeout("Still pending");

        PaymentResult result = service.retryUnknown(unknown.getId());

        assertThat(result.status()).isEqualTo(PaymentStatus.UNKNOWN);
        assertThat(biller.submitCalls.get()).isZero();
        assertThat(biller.queryCalls.get()).isEqualTo(1);
        Payment saved = repo.findById(unknown.getId()).orElseThrow();
        assertThat(saved.getRetryCount()).isEqualTo(retriesBefore + 1);
        assertThat(saved.getNextRetryAt())
                .isEqualTo(OffsetDateTime.parse("2026-12-09T10:05:00Z"));
        assertThat(publishedEvents).isEmpty();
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
        assertThat(biller.submitCalls.get()).isZero();
        assertThat(biller.queryCalls.get()).isEqualTo(1);
    }

    @Test
    void aPaymentOverTheDailyLimitIsRejectedBeforeAnyMoneyIsHeld() {
        wallet.available = new BigDecimal("500.00");
        limits.blockedReason = "Daily limit of 5,000.00 EGP exceeded for Basic verification";

        PaymentResult result = service.initiate(command("idem-limit", "350.00"));

        assertThat(result.status()).isEqualTo(PaymentStatus.REJECTED);
        assertThat(result.message()).contains("Daily limit");
        assertThat(wallet.holdCalls.get()).isZero();
        assertThat(biller.submitCalls.get()).isZero();
    }

    @Test
    void theLimitCheckSeesBothTheBillAndTheTotalAndExcludesThePaymentItself() {
        wallet.available = new BigDecimal("500.00");
        biller.next = BillerPaymentResult.confirmed("EXT-1");

        PaymentResult result = service.initiate(command("idem-ctx", "350.00"));

        assertThat(limits.lastCheck.billAmount()).isEqualByComparingTo("350.00");
        assertThat(limits.lastCheck.totalAmount()).isEqualByComparingTo("352.50");
        assertThat(limits.lastCheck.paymentId()).isEqualTo(result.paymentId());
    }

    @Test
    void inquiryShowsBillFeeAndTotalWithoutCreatingAPaymentOrHoldingMoney() {
        BillInquiryResult result =
                service.inquire(
                        new BillInquiryCommand(
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                UUID.randomUUID(),
                                "METER-1"));

        assertThat(result.billAmount()).isEqualByComparingTo("350.00");
        assertThat(result.feeAmount()).isEqualByComparingTo("2.50");
        assertThat(result.totalAmount()).isEqualByComparingTo("352.50");
        assertThat(result.remainingDailyLimit()).isEqualByComparingTo("4647.50");
        assertThat(wallet.holdCalls.get()).isZero();
        assertThat(inquiry.calls.get()).isEqualTo(1);
        assertThat(repo.byId).isEmpty();
    }

    @Test
    void inquiryRejectedByALimitCreatesNoPayment() {
        limits.blockedReason = "Payment amount must be between 5.00 EGP and 10,000.00 EGP";

        assertThatThrownBy(
                        () ->
                                service.inquire(
                                        new BillInquiryCommand(
                                                UUID.randomUUID(),
                                                UUID.randomUUID(),
                                                UUID.randomUUID(),
                                                "METER-1")))
                .isInstanceOf(BillInquiryRejectedException.class)
                .hasMessageContaining("between 5.00 EGP and 10,000.00 EGP");
        assertThat(wallet.holdCalls.get()).isZero();
        assertThat(repo.byId).isEmpty();
    }

    @Test
    void inquiryFailsWhenTheBillerCannotAnswerInsteadOfShowingAFakeBill() {
        inquiry.next = BillInquiryPort.InquiryResult.failure("Biller unreachable");

        assertThatThrownBy(
                        () ->
                                service.inquire(
                                        new BillInquiryCommand(
                                                UUID.randomUUID(),
                                                UUID.randomUUID(),
                                                UUID.randomUUID(),
                                                "METER-1")))
                .isInstanceOf(BillInquiryFailedException.class)
                .hasMessageContaining("unreachable");
        assertThat(wallet.holdCalls.get()).isZero();
    }

    @Test
    void inquiryRequiresACustomerReference() {
        assertThatThrownBy(
                        () ->
                                service.inquire(
                                        new BillInquiryCommand(
                                                UUID.randomUUID(),
                                                UUID.randomUUID(),
                                                UUID.randomUUID(),
                                                " ")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(inquiry.calls.get()).isZero();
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
        public Optional<Payment> findByReference(String reference) {
            return byId.values().stream()
                    .filter(payment -> payment.getReference().equals(reference))
                    .findFirst();
        }

        @Override
        public Optional<Payment> findByBillerExternalRef(String externalReference) {
            return byId.values().stream()
                    .filter(
                            payment ->
                                    externalReference.equals(payment.getBillerExternalRef()))
                    .findFirst();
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

        @Override
        public BigDecimal sumSpendSince(
                UUID customerId, OffsetDateTime since, UUID excludePaymentId) {
            return byId.values().stream()
                    .filter(payment -> customerId.equals(payment.getCustomerId()))
                    .filter(payment -> !payment.getCreatedAt().isBefore(since))
                    .filter(payment -> !payment.getId().equals(excludePaymentId))
                    .filter(
                            payment ->
                                    payment.getStatus() != PaymentStatus.REJECTED
                                            && payment.getStatus() != PaymentStatus.REFUNDED)
                    .map(Payment::getTotalAmount)
                    .reduce(new BigDecimal("0.00"), BigDecimal::add);
        }
    }

    private static final class FakeInquiry implements BillInquiryPort {
        InquiryResult next = InquiryResult.success(new BigDecimal("350.00"));
        AtomicInteger calls = new AtomicInteger();

        @Override
        public InquiryResult inquire(
                UUID billerId, UUID serviceId, String customerReference) {
            calls.incrementAndGet();
            return next;
        }
    }

    private static final class FakeLimits implements PaymentLimitPort {
        String blockedReason;
        BigDecimal remaining = new BigDecimal("5000.00");
        LimitCheck lastCheck;

        @Override
        public Optional<String> violation(LimitCheck check) {
            lastCheck = check;
            return Optional.ofNullable(blockedReason);
        }

        @Override
        public BigDecimal remainingDailyLimit(UUID customerId) {
            return remaining;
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
        AtomicInteger queryCalls = new AtomicInteger();
        BigDecimal lastAmount;
        String lastQueriedReference;
        Map<String, String> lastInput = Map.of();
        RuntimeException validationFailure;

        @Override
        public void validatePayment(UUID billerId, UUID serviceId, BigDecimal amount, Map<String, String> customerInput) {
            if (validationFailure != null) throw validationFailure;
        }

        @Override
        public BillerPaymentResult submitPayment(UUID billerId, String reference, BigDecimal amount) {
            submitCalls.incrementAndGet();
            lastAmount = amount;
            return next;
        }

        @Override
        public BillerPaymentResult submitPayment(
                UUID billerId, UUID serviceId, String reference, BigDecimal amount,
                Map<String, String> customerInput) {
            lastInput = customerInput;
            return submitPayment(billerId, reference, amount);
        }

        @Override
        public BillerPaymentResult queryStatus(UUID billerId, String reference) {
            queryCalls.incrementAndGet();
            lastQueriedReference = reference;
            return next;
        }
    }
}
