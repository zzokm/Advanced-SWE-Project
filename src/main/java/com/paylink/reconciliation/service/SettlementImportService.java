package com.paylink.reconciliation.service;

import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
import com.paylink.common.events.EventEnvelope;
import com.paylink.common.events.EventNames;
import com.paylink.common.events.EventPublisher;
import com.paylink.common.events.SettlementReceivedPayload;
import com.paylink.reconciliation.domain.InvalidSettlementFileException;
import com.paylink.reconciliation.domain.SettlementRow;
import com.paylink.reconciliation.domain.SettlementSource;
import com.paylink.reconciliation.persistence.SettlementFileEntity;
import com.paylink.reconciliation.persistence.SettlementFileRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Validates and stores a settlement file, then announces it with {@code settlement.received}.
 * A malformed or empty file is rejected and nothing is stored. A biller and day already stored are
 * not stored twice (FR-26, criteria 6 and 7). The comparison itself runs when the event arrives.
 */
@Service
public class SettlementImportService {

    /** settlement_files.biller_code is VARCHAR(50). */
    private static final int MAX_BILLER_CODE_LENGTH = 50;

    private final SettlementCsvParser parser;
    private final SettlementFileRepository files;
    private final EventPublisher events;
    private final AuditPort audit;
    private final TransactionTemplate transaction;

    public SettlementImportService(
            SettlementCsvParser parser,
            SettlementFileRepository files,
            EventPublisher events,
            AuditPort audit,
            PlatformTransactionManager transactionManager) {
        this.parser = parser;
        this.files = files;
        this.events = events;
        this.audit = audit;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    public SettlementImportResult importFile(
            String billerCode, LocalDate settlementDate, String content, SettlementSource source) {
        if (billerCode == null || billerCode.isBlank() || billerCode.length() > MAX_BILLER_CODE_LENGTH) {
            throw new InvalidSettlementFileException(
                    "The biller code must be 1 to " + MAX_BILLER_CODE_LENGTH + " characters");
        }
        List<SettlementRow> rows = parser.parse(content);

        Optional<SettlementFileEntity> existing =
                files.findByBillerCodeAndSettlementDate(billerCode, settlementDate);
        if (existing.isPresent()) {
            return resultOf(existing.get(), false);
        }
        try {
            SettlementFileEntity stored =
                    transaction.execute(
                            status ->
                                    store(billerCode, settlementDate, content, source, rows.size()));
            return resultOf(stored, true);
        } catch (DataIntegrityViolationException storedByAnotherImport) {
            return files.findByBillerCodeAndSettlementDate(billerCode, settlementDate)
                    .map(file -> resultOf(file, false))
                    .orElseThrow(() -> storedByAnotherImport);
        }
    }

    private SettlementFileEntity store(
            String billerCode,
            LocalDate settlementDate,
            String content,
            SettlementSource source,
            int rowCount) {
        SettlementFileEntity file =
                files.save(
                        new SettlementFileEntity(
                                billerCode, settlementDate, source, rowCount, content));
        audit.record(
                AuditEntry.byCurrentActor(
                        "SETTLEMENT_IMPORTED",
                        "SETTLEMENT_FILE",
                        file.getId(),
                        source + " " + billerCode + " " + settlementDate));
        // Sent after the commit, so the file exists when the event is read.
        events.publish(
                EventEnvelope.of(
                        EventNames.SETTLEMENT_RECEIVED,
                        new SettlementReceivedPayload(
                                file.getId(),
                                billerCode,
                                settlementDate,
                                rowCount,
                                source.name(),
                                OffsetDateTime.now())));
        return file;
    }

    private static SettlementImportResult resultOf(SettlementFileEntity file, boolean created) {
        return new SettlementImportResult(
                file.getId(),
                file.getBillerCode(),
                file.getSettlementDate(),
                file.getRowCount(),
                file.getStatus(),
                created);
    }
}
