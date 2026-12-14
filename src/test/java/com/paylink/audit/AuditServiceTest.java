package com.paylink.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
import com.paylink.audit.persistence.AuditLogEntity;
import com.paylink.audit.persistence.AuditLogRepository;
import com.paylink.config.Actor;
import com.paylink.config.ActorContext;
import com.paylink.config.Role;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** FR-25: who, when and why are stored, in the caller's transaction. */
@SpringBootTest
class AuditServiceTest {

    @Autowired AuditPort audit;
    @Autowired AuditLogRepository rows;
    @Autowired PlatformTransactionManager transactionManager;

    @AfterEach
    void clearActor() {
        ActorContext.clear();
    }

    @Test
    @DisplayName("The current actor, action, entity and reason are stored with a time")
    void recordsCurrentActor() {
        UUID entityId = UUID.randomUUID();
        ActorContext.set(new Actor("support-7", Role.SUPPORT));

        audit.record(AuditEntry.byCurrentActor("ACCOUNT_BLOCKED", "CUSTOMER", entityId, "fraud"));

        List<AuditLogEntity> saved = rows.findByEntityId(entityId);
        assertThat(saved).hasSize(1);
        AuditLogEntity row = saved.get(0);
        assertThat(row.getActorType()).isEqualTo("SUPPORT");
        assertThat(row.getActorId()).isEqualTo("support-7");
        assertThat(row.getAction()).isEqualTo("ACCOUNT_BLOCKED");
        assertThat(row.getEntityType()).isEqualTo("CUSTOMER");
        assertThat(row.getReason()).isEqualTo("fraud");
        assertThat(row.getCreatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Without a request actor the record is written by SYSTEM")
    void recordsSystemWhenNoActor() {
        UUID entityId = UUID.randomUUID();

        audit.record(AuditEntry.byCurrentActor("PAYMENT_RETRY", "PAYMENT", entityId, null));

        AuditLogEntity row = rows.findByEntityId(entityId).get(0);
        assertThat(row.getActorType()).isEqualTo("SYSTEM");
        assertThat(row.getActorId()).isEqualTo("system");
        assertThat(row.getReason()).isNull();
    }

    @Test
    @DisplayName("A reason longer than 255 characters is shortened, not rejected")
    void longReasonIsTruncated() {
        UUID entityId = UUID.randomUUID();

        audit.record(AuditEntry.bySystem("X", "PAYMENT", entityId, "r".repeat(300)));

        assertThat(rows.findByEntityId(entityId).get(0).getReason()).hasSize(255);
    }

    @Test
    @DisplayName("The audit row is rolled back with the caller's transaction")
    void rolledBackWithCaller() {
        UUID entityId = UUID.randomUUID();

        new TransactionTemplate(transactionManager)
                .executeWithoutResult(
                        status -> {
                            audit.record(AuditEntry.bySystem("X", "PAYMENT", entityId, "r"));
                            status.setRollbackOnly();
                        });

        assertThat(rows.findByEntityId(entityId)).isEmpty();
    }

    @Test
    @DisplayName("The audit row is kept when the caller's transaction commits")
    void committedWithCaller() {
        UUID entityId = UUID.randomUUID();

        new TransactionTemplate(transactionManager)
                .executeWithoutResult(
                        status -> audit.record(AuditEntry.bySystem("X", "PAYMENT", entityId, "r")));

        assertThat(rows.findByEntityId(entityId)).hasSize(1);
    }
}
