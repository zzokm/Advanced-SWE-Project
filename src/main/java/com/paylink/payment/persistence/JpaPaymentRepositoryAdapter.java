package com.paylink.payment.persistence;

import com.paylink.payment.domain.Payment;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.PaymentRepositoryPort;
import com.paylink.payment.port.PaymentWriteConflictException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/** Stores payments in PostgreSQL through Spring Data JPA. */
@Component
public class JpaPaymentRepositoryAdapter implements PaymentRepositoryPort {

    private final PaymentJpaRepository repository;

    public JpaPaymentRepositoryAdapter(PaymentJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Payment> findByIdempotencyKey(String idempotencyKey) {
        return repository.findByIdempotencyKey(idempotencyKey).map(this::toDomain);
    }

    @Override
    public Optional<Payment> findById(UUID paymentId) {
        return repository.findById(paymentId).map(this::toDomain);
    }

    @Override
    public Optional<Payment> findByReference(String reference) {
        return repository.findByReference(reference).map(this::toDomain);
    }

    @Override
    public Optional<Payment> findByBillerExternalRef(String externalReference) {
        return repository.findFirstByBillerExternalRef(externalReference).map(this::toDomain);
    }

    @Override
    public Payment save(Payment payment) {
        PaymentEntity entity = repository.findById(payment.getId()).orElseGet(PaymentEntity::new);
        copy(payment, entity);
        try {
            // Flush now so a uniqueness race is reported here, before the caller moves money.
            repository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException e) {
            throw new PaymentWriteConflictException(
                    "Payment key or reference already exists: " + payment.getIdempotencyKey(), e);
        }
        return payment;
    }

    @Override
    public List<Payment> findDueUnknown(OffsetDateTime now, int limit) {
        return repository
                .findByStateAndNextRetryAtLessThanEqualOrderByNextRetryAt(
                        PaymentStatus.UNKNOWN, now, PageRequest.of(0, Math.max(1, limit)))
                .stream()
                .map(this::toDomain)
                .toList();
    }

    @Override
    public long countByCustomerSince(UUID customerId, OffsetDateTime since) {
        return repository.countByCustomerIdAndCreatedAtAfter(customerId, since);
    }

    @Override
    public BigDecimal sumSpendSince(UUID customerId, OffsetDateTime since, UUID excludePaymentId) {
        BigDecimal sum =
                excludePaymentId == null
                        ? repository.sumCommittedSince(customerId, since)
                        : repository.sumCommittedSinceExcluding(
                                customerId, since, excludePaymentId);
        // sum() over an empty set is null in SQL; the limit rules expect 0.00.
        return sum == null ? new BigDecimal("0.00") : sum.setScale(2, RoundingMode.HALF_UP);
    }

    private void copy(Payment payment, PaymentEntity entity) {
        entity.setId(payment.getId());
        entity.setReference(payment.getReference());
        entity.setIdempotencyKey(payment.getIdempotencyKey());
        entity.setCustomerId(payment.getCustomerId());
        entity.setWalletId(payment.getWalletId());
        entity.setBillerId(payment.getBillerId());
        entity.setServiceId(payment.getServiceId());
        entity.setAgentId(payment.getAgentId());
        entity.setCustomerInput(payment.getCustomerInput());
        entity.setBillAmount(payment.getBillAmount());
        entity.setFeeAmount(payment.getFeeAmount());
        entity.setTotalAmount(payment.getTotalAmount());
        entity.setState(payment.getStatus());
        entity.setFailureReason(payment.getFailureReason());
        entity.setFailureCode(payment.getFailureCode());
        entity.setBillerExternalRef(payment.getBillerExternalRef());
        entity.setRetryCount(payment.getRetryCount());
        entity.setNextRetryAt(payment.getNextRetryAt());
        entity.setCreatedAt(payment.getCreatedAt());
        entity.setUpdatedAt(payment.getUpdatedAt());
    }

    private Payment toDomain(PaymentEntity entity) {
        return Payment.rehydrate(
                entity.getId(),
                entity.getReference(),
                entity.getIdempotencyKey(),
                entity.getCustomerId(),
                entity.getWalletId(),
                entity.getBillerId(),
                entity.getServiceId(),
                entity.getAgentId(),
                entity.getBillAmount(),
                entity.getFeeAmount(),
                entity.getTotalAmount(),
                entity.getState(),
                entity.getFailureReason(),
                entity.getBillerExternalRef(),
                entity.getRetryCount(),
                entity.getNextRetryAt(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getCustomerInput(),
                entity.getFailureCode());
    }
}
