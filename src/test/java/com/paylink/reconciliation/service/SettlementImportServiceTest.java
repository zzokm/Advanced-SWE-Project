package com.paylink.reconciliation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.paylink.audit.persistence.AuditLogEntity;
import com.paylink.audit.persistence.AuditLogRepository;
import com.paylink.common.events.EventEnvelope;
import com.paylink.common.events.EventNames;
import com.paylink.common.events.EventPublisher;
import com.paylink.common.events.SettlementReceivedPayload;
import com.paylink.config.Actor;
import com.paylink.config.ActorContext;
import com.paylink.config.Role;
import com.paylink.reconciliation.domain.InvalidSettlementFileException;
import com.paylink.reconciliation.domain.SettlementFileStatus;
import com.paylink.reconciliation.domain.SettlementSource;
import com.paylink.reconciliation.persistence.SettlementFileRepository;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

/** FR-26, criteria 6 and 7: validate, store once, announce, audit. */
@SpringBootTest
class SettlementImportServiceTest {

    private static final String FILE =
            "payment_reference,biller_reference,amount,paid_at\n"
                    + "PAY-1,ELEC-PAY-1,350.00,2026-12-12T14:03:11+02:00\n"
                    + "PAY-2,ELEC-PAY-2,10.50,2026-12-12T15:40:02+02:00\n";
    private static final LocalDate DAY = LocalDate.parse("2026-12-12");

    @Autowired SettlementImportService importer;
    @Autowired SettlementFileRepository files;
    @Autowired AuditLogRepository auditRows;
    @MockBean EventPublisher events;

    @AfterEach
    void clearActor() {
        ActorContext.clear();
    }

    private static String newBiller() {
        return "B-" + UUID.randomUUID();
    }

    @Test
    @DisplayName("A valid file is stored as Received and announced with settlement.received")
    void validFileIsStoredAndAnnounced() {
        String biller = newBiller();

        SettlementImportResult result =
                importer.importFile(biller, DAY, FILE, SettlementSource.MANUAL_IMPORT);

        assertThat(result.created()).isTrue();
        assertThat(result.rowCount()).isEqualTo(2);
        assertThat(result.status()).isEqualTo(SettlementFileStatus.RECEIVED);
        assertThat(files.findById(result.settlementId())).isPresent();

        @SuppressWarnings("rawtypes")
        ArgumentCaptor<EventEnvelope> sent = ArgumentCaptor.forClass(EventEnvelope.class);
        verify(events).publish(sent.capture());
        assertThat(sent.getValue().eventName()).isEqualTo(EventNames.SETTLEMENT_RECEIVED);
        SettlementReceivedPayload payload = (SettlementReceivedPayload) sent.getValue().payload();
        assertThat(payload.settlementId()).isEqualTo(result.settlementId());
        assertThat(payload.billerCode()).isEqualTo(biller);
        assertThat(payload.rowCount()).isEqualTo(2);
        assertThat(payload.source()).isEqualTo("MANUAL_IMPORT");
    }

    @Test
    @DisplayName("The same biller and day is stored and announced only once")
    void sameBillerAndDayIsImportedOnce() {
        String biller = newBiller();

        SettlementImportResult first =
                importer.importFile(biller, DAY, FILE, SettlementSource.PULL);
        SettlementImportResult second =
                importer.importFile(biller, DAY, FILE, SettlementSource.MANUAL_IMPORT);

        assertThat(second.created()).isFalse();
        assertThat(second.settlementId()).isEqualTo(first.settlementId());
        verify(events, times(1)).publish(any());
    }

    @Test
    @DisplayName("A malformed file is rejected, nothing is stored and nothing is announced")
    void malformedFileStoresNothing() {
        String biller = newBiller();

        assertThatThrownBy(
                        () ->
                                importer.importFile(
                                        biller,
                                        DAY,
                                        "payment_reference,biller_reference,amount,paid_at\n"
                                                + "PAY-1,ELEC-PAY-1,350,2026-12-12T14:03:11+02:00\n",
                                        SettlementSource.MANUAL_IMPORT))
                .isInstanceOf(InvalidSettlementFileException.class);

        assertThat(files.findByBillerCodeAndSettlementDate(biller, DAY)).isEmpty();
        verifyNoInteractions(events);
    }

    @Test
    @DisplayName("An import is audited with the actor who made it")
    void importIsAudited() {
        ActorContext.set(new Actor("support-7", Role.SUPPORT));

        SettlementImportResult result =
                importer.importFile(newBiller(), DAY, FILE, SettlementSource.MANUAL_IMPORT);

        AuditLogEntity row = auditRows.findByEntityId(result.settlementId()).get(0);
        assertThat(row.getAction()).isEqualTo("SETTLEMENT_IMPORTED");
        assertThat(row.getActorType()).isEqualTo("SUPPORT");
        assertThat(row.getActorId()).isEqualTo("support-7");
        assertThat(row.getEntityType()).isEqualTo("SETTLEMENT_FILE");
    }
}
