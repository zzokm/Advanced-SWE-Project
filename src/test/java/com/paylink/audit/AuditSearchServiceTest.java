package com.paylink.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.audit.api.AuditRecordView;
import com.paylink.audit.persistence.AuditLogEntity;
import com.paylink.audit.persistence.AuditLogRepository;
import com.paylink.audit.service.AuditSearchService;
import java.time.Instant;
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
@Import(AuditSearchService.class)
class AuditSearchServiceTest {

    @Autowired AuditSearchService service;
    @Autowired AuditLogRepository repository;

    UUID walletId;
    UUID paymentId;
    Instant t1;
    Instant t2;
    Instant t3;

    @BeforeEach
    void seed() {
        walletId = UUID.randomUUID();
        paymentId = UUID.randomUUID();
        t1 = Instant.parse("2026-12-10T10:00:00Z");
        t2 = Instant.parse("2026-12-11T10:00:00Z");
        t3 = Instant.parse("2026-12-12T10:00:00Z");

        repository.save(
                new AuditLogEntity(
                        "ADMIN",
                        "admin-1",
                        "WALLET_TOP_UP",
                        "WALLET",
                        walletId,
                        "TOP_UP",
                        null,
                        t2));
        repository.save(
                new AuditLogEntity(
                        "SYSTEM",
                        "system",
                        "PAYMENT_INITIATED",
                        "PAYMENT",
                        paymentId,
                        "Initiated",
                        null,
                        t1));
        repository.save(
                new AuditLogEntity(
                        "SUPPORT",
                        "support-7",
                        "ACCOUNT_BLOCKED",
                        "CUSTOMER",
                        walletId,
                        "Fraud",
                        null,
                        t3));
    }

    @Test
    void searchesByEntityActorAndDateRangeInChronologicalOrder() {
        List<AuditRecordView> all = service.search(null, null, null, null, null);
        assertThat(all)
                .extracting(AuditRecordView::action)
                .containsExactly("PAYMENT_INITIATED", "WALLET_TOP_UP", "ACCOUNT_BLOCKED");

        assertThat(service.search(walletId, null, null, null, null)).hasSize(2);
        assertThat(service.search(walletId, "WALLET", null, null, null))
                .extracting(AuditRecordView::action)
                .containsExactly("WALLET_TOP_UP");
        assertThat(service.search(null, null, "support-7", null, null))
                .extracting(AuditRecordView::action)
                .containsExactly("ACCOUNT_BLOCKED");
        assertThat(service.search(null, null, null, t1, t2))
                .extracting(AuditRecordView::action)
                .containsExactly("PAYMENT_INITIATED", "WALLET_TOP_UP");
    }

    @Test
    void rejectsInvertedDateRange() {
        assertThatThrownBy(() -> service.search(null, null, null, t3, t1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
