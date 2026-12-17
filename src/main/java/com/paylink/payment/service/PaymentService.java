package com.paylink.payment.service;

import com.paylink.accounts.api.HoldResult;
import com.paylink.accounts.api.WalletOperations;
import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
import com.paylink.common.events.EventEnvelope;
import com.paylink.common.events.EventPublisher;
import com.paylink.common.events.PaymentCompletedPayload;
import com.paylink.common.events.PaymentFailedPayload;
import com.paylink.payment.api.BillInquiryCommand;
import com.paylink.payment.api.BillInquiryResult;
import com.paylink.payment.api.PaymentCommand;
import com.paylink.payment.api.PaymentResult;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.AgentValidationPort;
import com.paylink.payment.port.BillInquiryPort;
import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.port.BillerGatewayPort.BillerPaymentResult;
import com.paylink.payment.port.FeeCalculationPort;
import com.paylink.payment.port.FraudCheckPort;
import com.paylink.payment.port.FraudCheckPort.FraudDecision;
import com.paylink.payment.port.FraudContext;
import com.paylink.payment.port.PaymentCompletionListener;
import com.paylink.payment.port.PaymentLimitPort;
import com.paylink.payment.port.PaymentLimitPort.LimitCheck;
import com.paylink.payment.port.PaymentRepositoryPort;
import com.paylink.payment.port.PaymentResolution;
import com.paylink.payment.port.PaymentTransitionRecorder;
import com.paylink.payment.port.PaymentWriteConflictException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Payment orchestration.
 *
 * <p>Implements the safe core flow: bill inquiry, idempotency, limits, fraud check, hold, biller
 * call, timeout->UNKNOWN, and failure refund. It uses ports so biller/fee/fraud implementations
 * can be plugged in by other team members.
 */
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final List<Integer> RETRY_MINUTES = List.of(1, 5, 15);

    private final PaymentRepositoryPort payments;
    private final WalletOperations wallet;
    private final FraudCheckPort fraud;
    private final FeeCalculationPort fees;
    private final BillerGatewayPort billerGateway;
    private final BillInquiryPort billInquiry;
    private final PaymentLimitPort limits;
    private final Clock clock;
    private final EventPublisher events;
    private final PaymentTransitionRecorder transitions;
    private final AuditPort audit;
    private final PaymentCompletionListener completion;
    private final AgentValidationPort agents;

    public PaymentService(
            PaymentRepositoryPort payments,
            WalletOperations wallet,
            FraudCheckPort fraud,
            FeeCalculationPort fees,
            BillerGatewayPort billerGateway,
            BillInquiryPort billInquiry,
            PaymentLimitPort limits,
            Clock clock,
            EventPublisher events,
            PaymentTransitionRecorder transitions) {
        this(
                payments,
                wallet,
                fraud,
                fees,
                billerGateway,
                billInquiry,
                limits,
                clock,
                events,
                entry -> {},
                transitions,
                payment -> {},
                agentId -> true);
    }

    public PaymentService(
            PaymentRepositoryPort payments,
            WalletOperations wallet,
            FraudCheckPort fraud,
            FeeCalculationPort fees,
            BillerGatewayPort billerGateway,
            BillInquiryPort billInquiry,
            PaymentLimitPort limits,
            Clock clock,
            EventPublisher events,
            AuditPort audit) {
        this(
                payments,
                wallet,
                fraud,
                fees,
                billerGateway,
                billInquiry,
                limits,
                clock,
                events,
                audit,
                (paymentId, from, to, reason, occurredAt) -> {},
                payment -> {},
                agentId -> true);
    }

    public PaymentService(
            PaymentRepositoryPort payments,
            WalletOperations wallet,
            FraudCheckPort fraud,
            FeeCalculationPort fees,
            BillerGatewayPort billerGateway,
            BillInquiryPort billInquiry,
            PaymentLimitPort limits,
            Clock clock,
            EventPublisher events,
            AuditPort audit,
            PaymentTransitionRecorder transitions) {
        this(
                payments,
                wallet,
                fraud,
                fees,
                billerGateway,
                billInquiry,
                limits,
                clock,
                events,
                audit,
                transitions,
                payment -> {},
                agentId -> true);
    }

    public PaymentService(
            PaymentRepositoryPort payments,
            WalletOperations wallet,
            FraudCheckPort fraud,
            FeeCalculationPort fees,
            BillerGatewayPort billerGateway,
            BillInquiryPort billInquiry,
            PaymentLimitPort limits,
            Clock clock,
            EventPublisher events,
            AuditPort audit,
            PaymentCompletionListener completion,
            AgentValidationPort agents) {
        this(
                payments,
                wallet,
                fraud,
                fees,
                billerGateway,
                billInquiry,
                limits,
                clock,
                events,
                audit,
                (paymentId, from, to, reason, occurredAt) -> {},
                completion,
                agents);
    }

    public PaymentService(
            PaymentRepositoryPort payments,
            WalletOperations wallet,
            FraudCheckPort fraud,
            FeeCalculationPort fees,
            BillerGatewayPort billerGateway,
            BillInquiryPort billInquiry,
            PaymentLimitPort limits,
            Clock clock,
            EventPublisher events,
            AuditPort audit,
            PaymentTransitionRecorder transitions,
            PaymentCompletionListener completion,
            AgentValidationPort agents) {
        this.payments = Objects.requireNonNull(payments, "payments");
        this.wallet = Objects.requireNonNull(wallet, "wallet");
        this.fraud = Objects.requireNonNull(fraud, "fraud");
        this.fees = Objects.requireNonNull(fees, "fees");
        this.billerGateway = Objects.requireNonNull(billerGateway, "billerGateway");
        this.billInquiry = Objects.requireNonNull(billInquiry, "billInquiry");
        this.limits = Objects.requireNonNull(limits, "limits");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.events = Objects.requireNonNull(events, "events");
        this.audit = Objects.requireNonNull(audit, "audit");
        this.transitions = Objects.requireNonNull(transitions, "transitions");
        this.completion = Objects.requireNonNull(completion, "completion");
        this.agents = Objects.requireNonNull(agents, "agents");
    }

    /** Keeps direct unit construction working; production wiring supplies the ports. */
    public PaymentService(
            PaymentRepositoryPort payments,
            WalletOperations wallet,
            FraudCheckPort fraud,
            FeeCalculationPort fees,
            BillerGatewayPort billerGateway,
            BillInquiryPort billInquiry,
            PaymentLimitPort limits,
            Clock clock) {
        this(
                payments,
                wallet,
                fraud,
                fees,
                billerGateway,
                billInquiry,
                limits,
                clock,
                event -> {},
                entry -> {},
                (paymentId, from, to, reason, occurredAt) -> {},
                payment -> {},
                agentId -> true);
    }

    public PaymentResult initiate(PaymentCommand command) {
        validate(command);
        Payment existing = payments.findByIdempotencyKey(command.idempotencyKey()).orElse(null);
        if (existing != null) {
            if (!sameRequest(existing, command)) {
                throw new IdempotencyConflictException(
                        "Idempotency key reused with different payload: " + command.idempotencyKey());
            }
            return toResult(existing, "Idempotent replay");
        }

        // An agent that does not exist could never be paid its commission, so refuse the payment
        // before anything is stored or held.
        if (command.agentId() != null && !agents.exists(command.agentId())) {
            throw new IllegalArgumentException("Unknown agent: " + command.agentId());
        }

        // Reject unknown/inactive services and invalid customer fields before persisting or holding money.
        billerGateway.validatePayment(
                command.billerId(), command.serviceId(), money(command.billAmount()), command.customerInput());

        BigDecimal billAmount = money(command.billAmount());
        BigDecimal feeAmount = money(fees.calculateFee(command.billerId(), command.serviceId(), billAmount));
        BigDecimal total = money(billAmount.add(feeAmount));

        Payment payment = new Payment(
                UUID.randomUUID(),
                "PAY-" + UUID.randomUUID(),
                command.idempotencyKey(),
                command.customerId(),
                command.walletId(),
                command.billerId(),
                command.serviceId(),
                command.agentId(),
                billAmount,
                feeAmount,
                total,
                PaymentStatus.INITIATED,
                OffsetDateTime.now(clock),
                command.customerInput());
        try {
            payment = payments.save(payment);
            recordTransition(payment, null, PaymentStatus.INITIATED, "Payment initiated");
        } catch (PaymentWriteConflictException e) {
            // Two requests with the same key raced. The winner is already stored; replay its
            // result instead of charging twice (hard case #1).
            Payment winner = payments.findByIdempotencyKey(command.idempotencyKey()).orElseThrow(() -> e);
            if (!sameRequest(winner, command)) {
                throw new IdempotencyConflictException(
                        "Idempotency key reused with different payload: " + command.idempotencyKey());
            }
            return toResult(winner, "Idempotent replay");
        }

        FraudDecision decision =
                fraud.evaluate(
                        new FraudContext(
                                command.customerId(),
                                command.walletId(),
                                payment.getId(),
                                billAmount,
                                total));
        if (!decision.allowed()) {
            move(payment, PaymentStatus.REJECTED, decision.reason());
            Payment saved = payments.save(payment);
            audit.record(
                    AuditEntry.byCurrentActor(
                            "PAYMENT_REJECTED", "PAYMENT", saved.getId(), decision.reason()));
            return toResult(saved, decision.reason());
        }

        HoldResult holdResult = wallet.hold(command.walletId(), payment.getId(), total);
        if (holdResult == HoldResult.INSUFFICIENT_FUNDS) {
            move(payment, PaymentStatus.REJECTED, "INSUFFICIENT_FUNDS");
            Payment saved = payments.save(payment);
            audit.record(
                    AuditEntry.byCurrentActor(
                            "PAYMENT_REJECTED", "PAYMENT", saved.getId(), "INSUFFICIENT_FUNDS"));
            return toResult(saved, "Insufficient funds");
        }

        move(payment, PaymentStatus.FUNDS_HELD, "Funds held");
        move(payment, PaymentStatus.SENT_TO_BILLER, "Submitted to biller");
        payments.save(payment);

        // The biller is owed the bill amount only; the service fee is PayLink's income.
        BillerPaymentResult billerResult =
                billerGateway.submitPayment(command.billerId(), command.serviceId(), payment.getReference(),
                        billAmount, payment.getCustomerInput());
        return applyBillerResult(payment.getId(), billerResult);
    }

    /**
     * Bill inquiry (FR-8): shows the bill, the fee and the total without moving money. No payment,
     * hold or ledger entry is created. Limits are checked here so the customer learns about a
     * rejection before paying.
     */
    public BillInquiryResult inquire(BillInquiryCommand command) {
        validateInquiry(command);
        BillInquiryPort.InquiryResult answer =
                billInquiry.inquire(
                        command.billerId(), command.serviceId(), command.customerReference(), command.customerInput());
        if (!answer.available()) {
            throw new BillInquiryFailedException(answer.reason());
        }
        BigDecimal billAmount = money(answer.billAmount());
        BigDecimal feeAmount =
                money(fees.calculateFee(command.billerId(), command.serviceId(), billAmount));
        BigDecimal total = money(billAmount.add(feeAmount));

        limits.violation(
                        new LimitCheck(command.customerId(), null, billAmount, total))
                .ifPresent(
                        reason -> {
                            throw new BillInquiryRejectedException(reason);
                        });

        return new BillInquiryResult(
                command.billerId(),
                command.serviceId(),
                command.customerReference(),
                billAmount,
                feeAmount,
                total,
                money(limits.remainingDailyLimit(command.customerId()).subtract(total)));
    }

    public PaymentResult applyBillerResult(UUID paymentId, BillerPaymentResult result) {
        return applyBillerResult(paymentId, result, PaymentResolution.SYNC);
    }

    /**
     * Applies a biller answer and then publishes the final outcome. The resolution records how the
     * answer reached PayLink, as required by the event contract.
     */
    public PaymentResult applyBillerResult(
            UUID paymentId, BillerPaymentResult result, PaymentResolution resolution) {
        Payment payment = get(paymentId);
        if (payment.getStatus().isTerminal()) {
            return toResult(payment, "Payment already final");
        }

        boolean transitionedToCompleted = false;
        boolean transitionedToFailed = false;
        switch (result.status()) {
            case CONFIRMED -> {
                if (payment.getStatus() == PaymentStatus.SENT_TO_BILLER || payment.getStatus() == PaymentStatus.UNKNOWN) {
                    wallet.charge(payment.getId());
                    payment.markBillerExternalRef(result.externalReference());
                    payment.clearRetry();
                    move(payment, PaymentStatus.COMPLETED, "Biller confirmed");
                    transitionedToCompleted = true;
                }
            }
            case REFUSED -> {
                if (payment.getStatus() == PaymentStatus.SENT_TO_BILLER || payment.getStatus() == PaymentStatus.UNKNOWN) {
                    payment.clearRetry();
                    String failureCode = stableFailureCode(result.failureCode());
                    payment.setFailureCode(failureCode);
                    move(payment, PaymentStatus.FAILED,
                            safeFailureReason(failureCode, result.reason()));
                    refundFailedPayment(payment);
                    transitionedToFailed = true;
                }
            }
            case TIMEOUT -> {
                if (payment.getStatus() == PaymentStatus.SENT_TO_BILLER) {
                    payment.markBillerExternalRef(result.externalReference());
                    payment.setFailureCode(stableFailureCode(
                            result.failureCode() == null ? "BILLER_TIMEOUT" : result.failureCode()));
                    move(payment, PaymentStatus.UNKNOWN, "Biller timeout - pending confirmation");
                    scheduleNextRetry(payment);
                }
            }
            default -> throw new IllegalArgumentException("Unsupported biller result: " + result.status());
        }

        Payment saved = payments.save(payment);
        publishOutcome(saved, resolution);
        if (transitionedToCompleted) {
            audit.record(
                    AuditEntry.byCurrentActor(
                            "PAYMENT_COMPLETED", "PAYMENT", saved.getId(), "Biller confirmed"));
            recordFeeAccounting(saved);
        } else if (transitionedToFailed) {
            audit.record(
                    AuditEntry.byCurrentActor(
                            "PAYMENT_FAILED_REFUNDED",
                            "PAYMENT",
                            saved.getId(),
                            saved.getFailureReason()));
        }
        return toResult(saved, messageFor(saved));
    }

    /**
     * Records PayLink's fee income and the agent's commission. The customer has already paid, so a
     * failure here must not undo the payment: it is logged and AccountingRecoveryJob completes the
     * accounting later from the ledger.
     */
    private void recordFeeAccounting(Payment payment) {
        try {
            completion.onCompleted(payment);
        } catch (RuntimeException e) {
            log.error(
                    "Fee accounting failed for payment {}; the recovery job will retry",
                    payment.getId(),
                    e);
        }
    }

    private String messageFor(Payment payment) {
        return switch (payment.getStatus()) {
            case COMPLETED -> "Payment completed";
            case UNKNOWN -> "Biller did not answer; payment is being processed and money stays held";
            case REFUNDED -> payment.getFailureReason() == null
                    ? "Payment was refunded"
                    : payment.getFailureReason() + " Your held funds have been returned.";
            default -> "Biller result applied";
        };
    }

    /** Retry an UNKNOWN payment (max 3 attempts at 1,5,15 minutes). */
    public PaymentResult retryUnknown(UUID paymentId) {
        Payment payment = get(paymentId);
        if (payment.getStatus() != PaymentStatus.UNKNOWN) {
            return toResult(payment, "Payment not UNKNOWN");
        }
        if (payment.getRetryCount() >= RETRY_MINUTES.size()) {
            return toResult(payment, "Retry limit reached; waiting for reconciliation");
        }
        if (payment.getNextRetryAt() != null && OffsetDateTime.now(clock).isBefore(payment.getNextRetryAt())) {
            return toResult(payment, "Retry not due yet");
        }

        // Query the existing outcome; never resubmit a second payment for an UNKNOWN reference.
        BillerPaymentResult result =
                billerGateway.queryStatus(payment.getBillerId(), payment.getReference());
        if (result.status() == BillerGatewayPort.BillerPaymentStatus.TIMEOUT) {
            scheduleNextRetry(payment);
            return toResult(payments.save(payment), "Still unknown after retry");
        }
        return applyBillerResult(paymentId, result, PaymentResolution.RETRY);
    }

    /**
     * Retries every UNKNOWN payment whose 1/5/15 minute retry time has arrived. Called by the
     * scheduler; returns how many payments were processed.
     */
    public int retryDueUnknown(int limit) {
        if (limit <= 0) {
            return 0;
        }
        List<Payment> due = payments.findDueUnknown(OffsetDateTime.now(clock), limit);
        int processed = 0;
        for (Payment payment : due) {
            try {
                retryUnknown(payment.getId());
                processed++;
            } catch (RuntimeException e) {
                // One broken payment must not stop the other retries.
                log.warn("Retry failed for payment {}", payment.getId(), e);
            }
        }
        return processed;
    }

    /** Called when reconciliation/support confirms biller did not receive payment. */
    public PaymentResult markUnknownAsFailed(UUID paymentId, String reason) {
        return markUnknownAsFailed(paymentId, reason, PaymentResolution.RECONCILIATION);
    }

    public PaymentResult markUnknownAsFailed(
            UUID paymentId, String reason, PaymentResolution resolution) {
        Payment payment = get(paymentId);
        if (payment.getStatus() != PaymentStatus.UNKNOWN) {
            throw new IllegalStateException("Only UNKNOWN payments can be marked failed by reconciliation");
        }
        payment.clearRetry();
        payment.setFailureCode("BILLER_REFUSED");
        String effectiveReason = reason == null ? "Reconciliation: no payment at biller" : reason;
        move(payment, PaymentStatus.FAILED, effectiveReason);
        refundFailedPayment(payment);
        Payment saved = payments.save(payment);
        audit.record(
                AuditEntry.byCurrentActor(
                        "PAYMENT_MARKED_FAILED", "PAYMENT", saved.getId(), effectiveReason));
        publishOutcome(saved, resolution);
        return toResult(saved, "Unknown payment failed and refunded");
    }

    public PaymentResult getById(UUID paymentId) {
        return toResult(get(paymentId), "OK");
    }

    private void scheduleNextRetry(Payment payment) {
        if (payment.getRetryCount() >= RETRY_MINUTES.size()) {
            payment.clearRetry();
            return;
        }
        int minutes = RETRY_MINUTES.get(payment.getRetryCount());
        payment.scheduleRetry(OffsetDateTime.now(clock).plusMinutes(minutes));
    }

    /** Records every state change in time order for the support history (FR-20). */
    private void move(Payment payment, PaymentStatus next, String reason) {
        PaymentStatus from = payment.getStatus();
        payment.transitionTo(next, reason);
        recordTransition(payment, from, next, reason);
    }

    private void recordTransition(
            Payment payment, PaymentStatus from, PaymentStatus to, String reason) {
        transitions.record(
                payment.getId(), from, to, reason, payment.getUpdatedAt());
    }

    private void publishOutcome(Payment payment, PaymentResolution resolution) {
        if (payment.getStatus() == PaymentStatus.COMPLETED) {
            events.publish(
                    EventEnvelope.of(
                            "payment.completed",
                            new PaymentCompletedPayload(
                                    payment.getId(),
                                    payment.getReference(),
                                    payment.getCustomerId(),
                                    payment.getWalletId(),
                                    payment.getAgentId(),
                                    payment.getBillerId(),
                                    payment.getServiceId(),
                                    moneyText(payment.getBillAmount()),
                                    moneyText(payment.getFeeAmount()),
                                    moneyText(payment.getTotalAmount()),
                                    payment.getBillerExternalRef(),
                                    resolution.name(),
                                    payment.getUpdatedAt())));
        } else if (payment.getStatus() == PaymentStatus.FAILED
                || payment.getStatus() == PaymentStatus.REFUNDED) {
            // Failed is immediately followed by Refunded in the same use case, but the event is
            // still payment.failed: the customer is told that the held money is being returned.
            events.publish(
                    EventEnvelope.of(
                            "payment.failed",
                            new PaymentFailedPayload(
                                    payment.getId(),
                                    payment.getReference(),
                                    payment.getCustomerId(),
                                    payment.getWalletId(),
                                    payment.getAgentId(),
                                    payment.getBillerId(),
                                    payment.getServiceId(),
                                    moneyText(payment.getBillAmount()),
                                    moneyText(payment.getFeeAmount()),
                                    moneyText(payment.getTotalAmount()),
                                    payment.getFailureCode(),
                                    payment.getFailureReason(),
                                    resolution.name(),
                                    payment.getUpdatedAt())));
        }
    }

    private static String moneyText(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }

    private void refundFailedPayment(Payment payment) {
        wallet.release(payment.getId());
        move(payment, PaymentStatus.REFUNDED, "Hold released after failure");
    }

    private Payment get(UUID paymentId) {
        return payments.findById(paymentId).orElseThrow(() -> new PaymentNotFoundException(paymentId));
    }

    private boolean sameRequest(Payment payment, PaymentCommand command) {
        return Objects.equals(payment.getCustomerId(), command.customerId())
                && Objects.equals(payment.getWalletId(), command.walletId())
                && Objects.equals(payment.getBillerId(), command.billerId())
                && Objects.equals(payment.getServiceId(), command.serviceId())
                && Objects.equals(payment.getAgentId(), command.agentId())
                && Objects.equals(payment.getCustomerInput(), command.customerInput())
                && payment.getBillAmount().compareTo(money(command.billAmount())) == 0;
    }

    private void validate(PaymentCommand command) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(command.customerId(), "customerId");
        Objects.requireNonNull(command.walletId(), "walletId");
        Objects.requireNonNull(command.billerId(), "billerId");
        Objects.requireNonNull(command.serviceId(), "serviceId");
        if (command.idempotencyKey() == null || command.idempotencyKey().isBlank()) {
            throw new IllegalArgumentException("idempotencyKey is required");
        }
        money(command.billAmount());
        if (command.billAmount().signum() <= 0) {
            throw new IllegalArgumentException("billAmount must be positive");
        }
    }

    private void validateInquiry(BillInquiryCommand command) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(command.customerId(), "customerId");
        Objects.requireNonNull(command.billerId(), "billerId");
        Objects.requireNonNull(command.serviceId(), "serviceId");
        if ((command.customerReference() == null || command.customerReference().isBlank())
                && command.customerInput().isEmpty()) {
            throw new IllegalArgumentException("customer input is required");
        }
    }

    private BigDecimal money(BigDecimal amount) {
        if (amount == null) {
            throw new IllegalArgumentException("amount is required");
        }
        if (amount.scale() > 2) {
            throw new IllegalArgumentException("amount must have <= 2 decimals");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    private PaymentResult toResult(Payment payment, String message) {
        return new PaymentResult(
                payment.getId(),
                payment.getReference(),
                payment.getStatus(),
                payment.getBillAmount(),
                payment.getFeeAmount(),
                payment.getTotalAmount(),
                message,
                payment.getFailureCode(),
                payment.getFailureReason());
    }

    static String stableFailureCode(String code) {
        return switch (code == null ? "" : code) {
            case "BILLER_REFUSED", "BILLER_ERROR", "BILLER_TIMEOUT", "INVALID_BILLER_RESPONSE" -> code;
            default -> "BILLER_REFUSED";
        };
    }

    static String safeFailureReason(String code, String ignoredProviderReason) {
        return switch (code) {
            case "BILLER_ERROR" -> "The biller returned an error; your payment is being checked.";
            case "BILLER_TIMEOUT" -> "The biller did not respond; your payment is being checked.";
            case "INVALID_BILLER_RESPONSE" ->
                    "The biller response could not be confirmed; your payment is being checked.";
            default -> "The biller declined this payment.";
        };
    }
}
