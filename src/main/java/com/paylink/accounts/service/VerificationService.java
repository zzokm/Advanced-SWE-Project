package com.paylink.accounts.service;

import com.paylink.accounts.persistence.CustomerEntity;
import com.paylink.accounts.persistence.CustomerRepository;
import com.paylink.accounts.persistence.VerificationRequestEntity;
import com.paylink.accounts.persistence.VerificationRequestRepository;
import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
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

    /** Approving an already approved request changes nothing. */
    @Transactional
    public VerificationView approve(UUID requestId, String adminId) {
        VerificationRequestEntity request = findRequest(requestId);
        if (VerificationRequestEntity.APPROVED.equals(request.getStatus())) {
            return view(request);
        }
        requirePending(request, "approve");
        request.approve(adminId);
        findCustomer(request.getCustomerId()).markVerified();
        audit.record(
                new AuditEntry(
                        "ADMIN",
                        adminId,
                        "VERIFICATION_APPROVED",
                        "VERIFICATION_REQUEST",
                        request.getId(),
                        "Customer verification approved",
                        "{\"customerId\":\"" + request.getCustomerId() + "\"}"));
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
        request.reject(adminId, reason.trim());
        audit.record(
                new AuditEntry(
                        "ADMIN",
                        adminId,
                        "VERIFICATION_REJECTED",
                        "VERIFICATION_REQUEST",
                        request.getId(),
                        reason.trim(),
                        "{\"customerId\":\"" + request.getCustomerId() + "\"}"));
        return view(request);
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
