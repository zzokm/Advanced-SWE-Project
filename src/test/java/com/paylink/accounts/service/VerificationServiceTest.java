package com.paylink.accounts.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.accounts.persistence.CustomerEntity;
import com.paylink.accounts.persistence.CustomerRepository;
import com.paylink.audit.persistence.AuditLogEntity;
import com.paylink.audit.persistence.AuditLogRepository;
import com.paylink.audit.service.AuditService;
import com.paylink.config.Actor;
import com.paylink.config.ActorContext;
import com.paylink.config.Role;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest(
        properties = {
            "spring.flyway.enabled=false",
            "spring.jpa.hibernate.ddl-auto=create-drop"
        })
@Import({VerificationService.class, AuditService.class})
class VerificationServiceTest {

    @Autowired VerificationService service;
    @Autowired CustomerRepository customers;
    @Autowired AuditLogRepository auditLogs;

    UUID customerId;

    @BeforeEach
    void createCustomer() {
        customerId = customers.save(new CustomerEntity("Sara Ali", "01012345678", null)).getId();
    }

    private String levelOfCustomer() {
        return customers.findById(customerId).orElseThrow().getVerificationLevel();
    }

    @Test
    void submittingCreatesAPendingRequestAndKeepsTheCustomerBasic() {
        VerificationView view = service.submit(customerId, "national-id-photo");

        assertThat(view.status()).isEqualTo("PENDING");
        assertThat(levelOfCustomer()).isEqualTo("BASIC");
    }

    @Test
    void submittingTwiceReturnsTheSamePendingRequest() {
        VerificationView first = service.submit(customerId, "doc-1");
        VerificationView second = service.submit(customerId, "doc-2");

        assertThat(second.requestId()).isEqualTo(first.requestId());
    }

    @Test
    void approvingMakesTheCustomerVerified() {
        VerificationView pending = service.submit(customerId, "doc-1");

        VerificationView approved = service.approve(pending.requestId(), "admin-1");

        assertThat(approved.status()).isEqualTo("APPROVED");
        assertThat(levelOfCustomer()).isEqualTo("VERIFIED");
        List<AuditLogEntity> entries = auditLogs.findByEntityId(pending.requestId());
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).getActorId()).isEqualTo("admin-1");
        assertThat(entries.get(0).getAction()).isEqualTo("VERIFICATION_APPROVED");
    }

    @Test
    void approvingTwiceIsSafe() {
        VerificationView pending = service.submit(customerId, "doc-1");
        service.approve(pending.requestId(), "admin-1");

        VerificationView again = service.approve(pending.requestId(), "admin-1");

        assertThat(again.status()).isEqualTo("APPROVED");
        assertThat(auditLogs.findByEntityId(pending.requestId())).hasSize(1);
    }

    @Test
    void rejectingKeepsTheCustomerBasicAndAllowsANewRequest() {
        VerificationView pending = service.submit(customerId, "doc-1");

        VerificationView rejected = service.reject(pending.requestId(), "admin-1", "Blurry photo");

        assertThat(rejected.status()).isEqualTo("REJECTED");
        assertThat(levelOfCustomer()).isEqualTo("BASIC");
        assertThat(service.submit(customerId, "doc-2").status()).isEqualTo("PENDING");
        List<AuditLogEntity> entries = auditLogs.findByEntityId(pending.requestId());
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).getActorId()).isEqualTo("admin-1");
        assertThat(entries.get(0).getAction()).isEqualTo("VERIFICATION_REJECTED");
        assertThat(entries.get(0).getReason()).isEqualTo("Blurry photo");
    }

    @Test
    void aRejectedRequestCannotBeApproved() {
        VerificationView pending = service.submit(customerId, "doc-1");
        service.reject(pending.requestId(), "admin-1", "Blurry photo");

        assertThatThrownBy(() -> service.approve(pending.requestId(), "admin-1"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anAlreadyVerifiedCustomerCannotSubmitAgain() {
        VerificationView pending = service.submit(customerId, "doc-1");
        service.approve(pending.requestId(), "admin-1");

        assertThatThrownBy(() -> service.submit(customerId, "doc-2"))
                .isInstanceOf(AlreadyVerifiedException.class);
    }

    @Test
    void unknownCustomerAndUnknownRequestAreReported() {
        assertThatThrownBy(() -> service.submit(UUID.randomUUID(), "doc"))
                .isInstanceOf(CustomerNotFoundException.class);
        assertThatThrownBy(() -> service.approve(UUID.randomUUID(), "admin-1"))
                .isInstanceOf(VerificationRequestNotFoundException.class);
    }

    @Test
    void missingInformationOrReasonIsRejected() {
        assertThatThrownBy(() -> service.submit(customerId, " "))
                .isInstanceOf(IllegalArgumentException.class);
        VerificationView pending = service.submit(customerId, "doc-1");
        assertThatThrownBy(() -> service.reject(pending.requestId(), "admin-1", ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void usesValidatedActorContextIdentityForAuditWhenPresent() {
        VerificationView pending = service.submit(customerId, "doc-1");
        ActorContext.set(new Actor("real-admin", Role.ADMIN));
        try {
            service.approve(pending.requestId(), "spoofed-id");
        } finally {
            ActorContext.clear();
        }

        List<AuditLogEntity> entries = auditLogs.findByEntityId(pending.requestId());
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).getActorId()).isEqualTo("real-admin");
        assertThat(entries.get(0).getActorType()).isEqualTo("ADMIN");
    }
}
