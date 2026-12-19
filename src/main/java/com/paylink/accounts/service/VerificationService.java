package com.paylink.accounts.service;

import com.paylink.accounts.persistence.CustomerEntity;
import com.paylink.accounts.persistence.CustomerRepository;
import com.paylink.accounts.persistence.VerificationRequestEntity;
import com.paylink.accounts.persistence.VerificationRequestRepository;
import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
import com.paylink.config.Actor;
import com.paylink.config.ActorContext;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Upgrade from BASIC to VERIFIED (FR-2). A customer submits a request, which stays PENDING until
 * an Admin approves or rejects it. Only an approval changes the customer's level.
 */
@Service
public class VerificationService {

    private final CustomerRepository customers;
    private final VerificationRequestRepository requests;
    private final AuditPort audit;

    public VerificationService(
            CustomerRepository customers,
            VerificationRequestRepository requests,
            AuditPort audit) {
        this.customers = customers;
        this.requests = requests;
        this.audit = audit;
    }

    /** Submitting again while a request is pending returns that same request. */
    @Transactional
    public VerificationView submit(UUID customerId, String documentRef) {
        if (documentRef == null || documentRef.isBlank()) {
            throw new IllegalArgumentException("Verification information is required");
        }
        CustomerEntity customer = findCustomer(customerId);
        if (CustomerEntity.VERIFIED.equals(customer.getVerificationLevel())) {
            throw new AlreadyVerifiedException();
        }
        VerificationRequestEntity pending =
                requests.findFirstByCustomerIdAndStatus(
                                customerId, VerificationRequestEntity.PENDING)
                        .orElseGet(
                                () ->
                                        requests.save(
                                                new VerificationRequestEntity(
                                                        customerId, documentRef.trim())));
        return view(pending);
    }

    public record Pending(UUID id, UUID customerId, String documentRef, java.time.Instant createdAt, String status) {}

    public record LatestStatus(
            String verificationLevel,
            UUID requestId,
            String status,
            String documentRef,
            String rejectionReason,
            java.time.Instant createdAt,
            java.time.Instant decidedAt) {}

    @Transactional(readOnly = true)
    public LatestStatus latestForCustomer(UUID customerId) {
        CustomerEntity customer = findCustomer(customerId);
        return requests.findFirstByCustomerIdOrderByCreatedAtDescIdDesc(customerId)
                .map(
                        r ->
                                new LatestStatus(
                                        customer.getVerificationLevel(),
                                        r.getId(),
                                        r.getStatus(),
                                        r.getDocumentRef(),
                                        r.getRejectionReason(),
                                        r.getCreatedAt(),
                                        r.getDecidedAt()))
                .orElseGet(
                        () ->
                                new LatestStatus(
                                        customer.getVerificationLevel(),
                                        null,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null));
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Slice<Pending> pending(int page) {
        return requests.findByStatusOrderByCreatedAtAscIdAsc(VerificationRequestEntity.PENDING,
                org.springframework.data.domain.PageRequest.of(Math.max(0, page), 20))
                .map(r -> new Pending(r.getId(), r.getCustomerId(), r.getDocumentRef(), r.getCreatedAt(), r.getStatus()));
    }

    /** Approving an already approved request changes nothing. */
    @Transactional
    public VerificationView approve(UUID requestId, String adminId) {
        VerificationRequestEntity request = findRequest(requestId);
        if (VerificationRequestEntity.APPROVED.equals(request.getStatus())) {
            return view(request);
        }
        requirePending(request, "approve");
        String actorId = resolveAdminId(adminId);
        request.approve(actorId);
        findCustomer(request.getCustomerId()).markVerified();
        auditAction(
                "VERIFICATION_APPROVED",
                actorId,
                request,
                "Customer verification approved");
        return view(request);
    }

    /** A rejected customer stays BASIC and may submit a new request. */
    @Transactional
    public VerificationView reject(UUID requestId, String adminId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A rejection reason is required");
        }
        VerificationRequestEntity request = findRequest(requestId);
        if (VerificationRequestEntity.REJECTED.equals(request.getStatus())) {
            return view(request);
        }
        requirePending(request, "reject");
        String actorId = resolveAdminId(adminId);
        request.reject(actorId, reason.trim());
        auditAction("VERIFICATION_REJECTED", actorId, request, reason.trim());
        return view(request);
    }

    private static String resolveAdminId(String fallbackAdminId) {
        return ActorContext.current().map(Actor::id).orElse(fallbackAdminId);
    }

    private void auditAction(
            String action, String fallbackAdminId, VerificationRequestEntity request, String reason) {
        AuditEntry entry =
                ActorContext.current().isPresent()
                        ? AuditEntry.byCurrentActor(
                                action, "VERIFICATION_REQUEST", request.getId(), reason)
                        : new AuditEntry(
                                "ADMIN",
                                fallbackAdminId,
                                action,
                                "VERIFICATION_REQUEST",
                                request.getId(),
                                reason,
                                null);
        audit.record(entry.withMetadata("{\"customerId\":\"" + request.getCustomerId() + "\"}"));
    }

    private void requirePending(VerificationRequestEntity request, String action) {
        if (!VerificationRequestEntity.PENDING.equals(request.getStatus())) {
            throw new IllegalStateException(
                    "Cannot " + action + " a request that is " + request.getStatus());
        }
    }

    private CustomerEntity findCustomer(UUID customerId) {
        return customers.findById(customerId)
                .orElseThrow(() -> new CustomerNotFoundException(customerId));
    }

    private VerificationRequestEntity findRequest(UUID requestId) {
        return requests.findById(requestId)
                .orElseThrow(() -> new VerificationRequestNotFoundException(requestId));
    }

    private VerificationView view(VerificationRequestEntity request) {
        return new VerificationView(request.getId(), request.getCustomerId(), request.getStatus());
    }
}
