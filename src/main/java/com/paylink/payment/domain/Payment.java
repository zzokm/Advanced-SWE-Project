package com.paylink.payment.domain;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import java.util.Map;

/** Payment aggregate root (minimal skeleton for Member B flow). */
public class Payment {

    private final UUID id;
    private final String reference;
    private final String idempotencyKey;
    private final UUID customerId;
    private final UUID walletId;
    private final UUID billerId;
    private final UUID serviceId;
    private final UUID agentId;
    private final Map<String, String> customerInput;
    private final BigDecimal billAmount;
    private final BigDecimal feeAmount;
    private final BigDecimal totalAmount;
    private PaymentStatus status;
    private String failureReason;
    private String failureCode;
    private String billerExternalRef;
    private int retryCount;
    private OffsetDateTime nextRetryAt;
    private final OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    public Payment(
            UUID id,
            String reference,
            String idempotencyKey,
            UUID customerId,
            UUID walletId,
            UUID billerId,
            UUID serviceId,
            UUID agentId,
            BigDecimal billAmount,
            BigDecimal feeAmount,
            BigDecimal totalAmount,
            PaymentStatus status,
            OffsetDateTime createdAt) {
        this(id, reference, idempotencyKey, customerId, walletId, billerId, serviceId, agentId,
                billAmount, feeAmount, totalAmount, status, createdAt, Map.of());
    }

    public Payment(
            UUID id,
            String reference,
            String idempotencyKey,
            UUID customerId,
            UUID walletId,
            UUID billerId,
            UUID serviceId,
            UUID agentId,
            BigDecimal billAmount,
            BigDecimal feeAmount,
            BigDecimal totalAmount,
            PaymentStatus status,
            OffsetDateTime createdAt,
            Map<String, String> customerInput) {
        this.id = Objects.requireNonNull(id, "id");
        this.reference = requireText(reference, "reference");
        this.idempotencyKey = requireText(idempotencyKey, "idempotencyKey");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.walletId = Objects.requireNonNull(walletId, "walletId");
        this.billerId = Objects.requireNonNull(billerId, "billerId");
        this.serviceId = Objects.requireNonNull(serviceId, "serviceId");
        this.agentId = agentId;
        this.customerInput = customerInput == null ? Map.of() : Map.copyOf(customerInput);
        this.billAmount = requireMoney(billAmount, "billAmount");
        this.feeAmount = requireMoney(feeAmount, "feeAmount");
        this.totalAmount = requireMoney(totalAmount, "totalAmount");
        this.status = Objects.requireNonNull(status, "status");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = createdAt;
    }

    /**
     * Rebuilds a payment from storage without replaying the state machine.
     *
     * <p>This is the only way to restore a payment that is already in a later state. It is used by
     * the persistence adapter; business code must use {@link #transitionTo(PaymentStatus, String)}.
     */
    public static Payment rehydrate(
            UUID id,
            String reference,
            String idempotencyKey,
            UUID customerId,
            UUID walletId,
            UUID billerId,
            UUID serviceId,
            UUID agentId,
            BigDecimal billAmount,
            BigDecimal feeAmount,
            BigDecimal totalAmount,
            PaymentStatus status,
            String failureReason,
            String billerExternalRef,
            int retryCount,
            OffsetDateTime nextRetryAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt) {
        return rehydrate(id, reference, idempotencyKey, customerId, walletId, billerId, serviceId,
                agentId, billAmount, feeAmount, totalAmount, status, failureReason, billerExternalRef,
                retryCount, nextRetryAt, createdAt, updatedAt, Map.of(), null);
    }

    public static Payment rehydrate(
            UUID id,
            String reference,
            String idempotencyKey,
            UUID customerId,
            UUID walletId,
            UUID billerId,
            UUID serviceId,
            UUID agentId,
            BigDecimal billAmount,
            BigDecimal feeAmount,
            BigDecimal totalAmount,
            PaymentStatus status,
            String failureReason,
            String billerExternalRef,
            int retryCount,
            OffsetDateTime nextRetryAt,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt,
            Map<String, String> customerInput,
            String failureCode) {
        Payment payment =
                new Payment(
                        id,
                        reference,
                        idempotencyKey,
                        customerId,
                        walletId,
                        billerId,
                        serviceId,
                        agentId,
                        billAmount,
                        feeAmount,
                        totalAmount,
                        status,
                        createdAt,
                        customerInput);
        payment.failureReason = failureReason;
        payment.failureCode = failureCode;
        payment.billerExternalRef = billerExternalRef;
        payment.retryCount = retryCount;
        payment.nextRetryAt = nextRetryAt;
        payment.updatedAt = updatedAt == null ? createdAt : updatedAt;
        return payment;
    }

    public void transitionTo(PaymentStatus next, String reason) {
        PaymentStateMachine.transition(this.status, next, reason);
        this.status = next;
        this.updatedAt = OffsetDateTime.now();
        if (next == PaymentStatus.FAILED || next == PaymentStatus.REJECTED) {
            this.failureReason = reason;
        }
        if (next == PaymentStatus.COMPLETED) {
            this.failureReason = null;
            this.failureCode = null;
        }
    }

    public boolean hasSamePayload(Payment other) {
        return Objects.equals(customerId, other.customerId)
                && Objects.equals(walletId, other.walletId)
                && Objects.equals(billerId, other.billerId)
                && Objects.equals(serviceId, other.serviceId)
                && Objects.equals(agentId, other.agentId)
                && Objects.equals(customerInput, other.customerInput)
                && billAmount.compareTo(other.billAmount) == 0
                && totalAmount.compareTo(other.totalAmount) == 0;
    }

    public void markBillerExternalRef(String ref) {
        if (ref != null && !ref.isBlank()) {
            this.billerExternalRef = ref;
        }
    }

    public void setFailureCode(String failureCode) {
        this.failureCode = failureCode;
    }

    public void scheduleRetry(OffsetDateTime when) {
        this.retryCount += 1;
        this.nextRetryAt = when;
        this.updatedAt = OffsetDateTime.now();
    }

    public void clearRetry() {
        this.nextRetryAt = null;
        this.updatedAt = OffsetDateTime.now();
    }

    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " is required");
        }
        return value;
    }

    private static BigDecimal requireMoney(BigDecimal value, String name) {
        if (value == null || value.signum() < 0 || value.scale() > 2) {
            throw new IllegalArgumentException(name + " must be a non-negative amount with <= 2 decimals");
        }
        return value;
    }

    public UUID getId() { return id; }
    public String getReference() { return reference; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public UUID getCustomerId() { return customerId; }
    public UUID getWalletId() { return walletId; }
    public UUID getBillerId() { return billerId; }
    public UUID getServiceId() { return serviceId; }
    public UUID getAgentId() { return agentId; }
    public Map<String, String> getCustomerInput() { return customerInput; }
    public BigDecimal getBillAmount() { return billAmount; }
    public BigDecimal getFeeAmount() { return feeAmount; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public PaymentStatus getStatus() { return status; }
    public String getFailureReason() { return failureReason; }
    public String getFailureCode() { return failureCode; }
    public String getBillerExternalRef() { return billerExternalRef; }
    public int getRetryCount() { return retryCount; }
    public OffsetDateTime getNextRetryAt() { return nextRetryAt; }
    public OffsetDateTime getCreatedAt() { return createdAt; }
    public OffsetDateTime getUpdatedAt() { return updatedAt; }
}
