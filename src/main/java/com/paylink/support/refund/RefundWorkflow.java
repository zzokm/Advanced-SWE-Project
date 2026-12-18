package com.paylink.support.refund;

import com.paylink.accounts.api.RefundOperations;
import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
import com.paylink.config.ActorContext;
import com.paylink.notifications.domain.NotificationChannel;
import com.paylink.notifications.persistence.NotificationMessageEntity;
import com.paylink.notifications.persistence.NotificationMessageRepository;
import com.paylink.payment.domain.PaymentStatus;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RefundWorkflow {
    private final CompletedPaymentRefundRepository refunds;
    private final PaymentRepositoryPort payments;
    private final RefundOperations wallet;
    private final AuditPort audit;
    private final NotificationMessageRepository messages;

    public RefundWorkflow(CompletedPaymentRefundRepository refunds, PaymentRepositoryPort payments,
            RefundOperations wallet, AuditPort audit, NotificationMessageRepository messages) {
        this.refunds = refunds; this.payments = payments; this.wallet = wallet;
        this.audit = audit; this.messages = messages;
    }

    @Transactional
    public CompletedPaymentRefund request(UUID customer, UUID paymentId, String reason) {
        var payment = payments.findById(paymentId).filter(p -> p.getCustomerId().equals(customer))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (payment.getStatus() != PaymentStatus.COMPLETED)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only completed payments can be refunded");
        var existing = refunds.findByPaymentIdAndCustomerId(paymentId, customer);
        if (existing.isPresent()) return existing.get();
        try {
            var refund = refunds.saveAndFlush(new CompletedPaymentRefund(paymentId, customer, payment.getReference(), payment.getTotalAmount(), reason));
            audit.record(new AuditEntry("CUSTOMER", customer.toString(), "REFUND_REQUESTED", "REFUND", refund.getId(), reason, null));
            return refund;
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A refund already exists", e);
        }
    }

    @Transactional(readOnly = true)
    public CompletedPaymentRefund customerStatus(UUID customer, UUID paymentId) {
        return refunds.findByPaymentIdAndCustomerId(paymentId, customer).orElse(null);
    }

    @Transactional(readOnly = true)
    public Page<CompletedPaymentRefund> list(int page) {
        if (page < 0 || page > 10000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return refunds.findByStatusOrderByCreatedAtDesc(CompletedPaymentRefund.Status.REQUESTED, PageRequest.of(page, 20));
    }

    @Transactional(readOnly = true)
    public Page<CompletedPaymentRefund> customerList(UUID customer, int page) {
        if (page < 0 || page > 10000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        return refunds.findByCustomerIdOrderByCreatedAtDesc(customer, PageRequest.of(page, 20));
    }

    @Transactional
    public CompletedPaymentRefund decide(UUID id, boolean approve, String reason) {
        var actor = ActorContext.current().orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        return decideAs(id, approve, reason, actor);
    }

    @Transactional
    public CompletedPaymentRefund decidePreview(UUID customer, UUID id, boolean approve, String reason) {
        if (!customer.equals(com.paylink.preview.PreviewSeedService.PREVIEW_CUSTOMER_ID))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        var owned = refunds.findById(id).filter(r -> r.getCustomerId().equals(customer))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return decideAs(owned.getId(), approve, reason, new com.paylink.config.Actor("preview-support", com.paylink.config.Role.SUPPORT));
    }

    private CompletedPaymentRefund decideAs(UUID id, boolean approve, String reason, com.paylink.config.Actor actor) {
        var refund = refunds.lockById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var target = approve ? CompletedPaymentRefund.Status.APPROVED : CompletedPaymentRefund.Status.REJECTED;
        if (refund.getStatus() == target) return refund;
        if (refund.getStatus() != CompletedPaymentRefund.Status.REQUESTED)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Refund already decided");
        if (approve) wallet.refundCompletedPayment(refund.getPaymentId(), refund.getId());
        refund.decide(target, actor.id(), reason);
        audit.record(new AuditEntry(actor.role().name(), actor.id(), "REFUND_" + target.name(), "REFUND", id, reason, null));
        var message = new NotificationMessageEntity(UUID.randomUUID(), "refund." + target.name().toLowerCase(java.util.Locale.ROOT),
                refund.getPaymentId(), refund.getCustomerId(), NotificationChannel.PUSH, "refund",
                refund.getCustomerId().toString(), "Refund REF-" + id + " for payment " + refund.getPaymentReference()
                        + (approve ? " was approved and credited to your wallet." : " was rejected."));
        message.markDelivered();
        messages.save(message);
        return refund;
    }
}
