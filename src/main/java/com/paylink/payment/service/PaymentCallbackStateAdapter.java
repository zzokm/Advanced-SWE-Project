package com.paylink.payment.service;

import com.paylink.accounts.api.WalletOperations;
import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.CallbackStatePort;
import com.paylink.payment.port.PaymentRepositoryPort;
import com.paylink.payment.port.PaymentTransitionRecorder;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * J-CB-01: applies a verified TopUpNet callback to the stored payment exactly once. Wallet
 * operations and transition recording stay inside one transaction; a final payment is returned
 * unchanged so duplicate callbacks cannot move money or publish a second lifecycle event.
 */
@Component
public class PaymentCallbackStateAdapter implements CallbackStatePort {

    private final PaymentRepositoryPort payments;
    private final WalletOperations wallet;
    private final PaymentTransitionRecorder transitions;

    public PaymentCallbackStateAdapter(
            PaymentRepositoryPort payments,
            WalletOperations wallet,
            PaymentTransitionRecorder transitions) {
        this.payments = Objects.requireNonNull(payments, "payments");
        this.wallet = Objects.requireNonNull(wallet, "wallet");
        this.transitions = Objects.requireNonNull(transitions, "transitions");
    }

    @Override
    @Transactional
    public CallbackApplyResult applyVerifiedCallback(CallbackCommand command) {
        Objects.requireNonNull(command, "command");
        Payment payment =
                resolve(command)
                        .orElseThrow(
                                () ->
                                        new PaymentNotFoundException(
                                                command.paymentReference() == null
                                                        ? command.billerExternalRef()
                                                        : command.paymentReference()));
        if (payment.getStatus() != PaymentStatus.UNKNOWN
                && payment.getStatus() != PaymentStatus.SENT_TO_BILLER) {
            return toResult(ApplyStatus.ALREADY_FINAL, payment);
        }

        payment.markBillerExternalRef(command.billerExternalRef());
        switch (command.outcome()) {
            case COMPLETED -> {
                wallet.charge(payment.getId());
                payment.clearRetry();
                move(payment, PaymentStatus.COMPLETED, "Biller callback confirmed");
            }
            case FAILED -> {
                payment.clearRetry();
                String failureCode =
                        PaymentService.stableFailureCode(
                                command.failureCode() == null
                                        ? "BILLER_REFUSED"
                                        : command.failureCode());
                String failureReason =
                        PaymentService.safeFailureReason(failureCode, command.failureReason());
                payment.setFailureCode(failureCode);
                move(payment, PaymentStatus.FAILED, failureReason);
                wallet.release(payment.getId());
                move(payment, PaymentStatus.REFUNDED, "Hold released after failure");
            }
        }
        Payment saved = payments.save(payment);
        return toResult(ApplyStatus.APPLIED, saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<UUID> findPaymentId(CallbackCommand command) {
        if (command == null) {
            return Optional.empty();
        }
        return resolve(command).map(Payment::getId);
    }

    private Optional<Payment> resolve(CallbackCommand command) {
        if (command.paymentReference() != null && !command.paymentReference().isBlank()) {
            Optional<Payment> byReference = payments.findByReference(command.paymentReference().trim());
            if (byReference.isPresent()) {
                return byReference;
            }
        }
        if (command.billerExternalRef() != null && !command.billerExternalRef().isBlank()) {
            Optional<Payment> byProviderReference =
                    payments.findByBillerExternalRef(command.billerExternalRef().trim());
            if (byProviderReference.isPresent()) {
                return byProviderReference;
            }
        }
        return Optional.empty();
    }

    private void move(Payment payment, PaymentStatus next, String reason) {
        PaymentStatus from = payment.getStatus();
        payment.transitionTo(next, reason);
        transitions.record(payment.getId(), from, next, reason, payment.getUpdatedAt());
    }

    private static CallbackApplyResult toResult(ApplyStatus status, Payment payment) {
        return new CallbackApplyResult(
                status,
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
                payment.getFailureReason());
    }

    private static String moneyText(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
