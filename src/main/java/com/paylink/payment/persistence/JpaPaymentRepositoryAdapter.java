package com.paylink.payment.persistence;

import com.paylink.payment.domain.Payment;
import com.paylink.payment.port.PaymentRepositoryPort;
import com.paylink.payment.port.PaymentWriteConflictException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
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

    private void copy(Payment payment, PaymentEntity entity) {
        entity.setId(payment.getId());
        entity.setReference(payment.getReference());
        entity.setIdempotencyKey(payment.getIdempotencyKey());
        entity.setCustomerId(payment.getCustomerId());
        entity.setWalletId(payment.getWalletId());
        entity.setBillerId(payment.getBillerId());
        entity.setServiceId(payment.getServiceId());
        entity.setAgentId(payment.getAgentId());
        entity.setBillAmount(payment.getBillAmount());
        entity.setFeeAmount(payment.getFeeAmount());
        entity.setTotalAmount(payment.getTotalAmount());
        entity.setState(payment.getStatus());
        entity.setFailureReason(payment.getFailureReason());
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
                entity.getUpdatedAt());
    }
}
