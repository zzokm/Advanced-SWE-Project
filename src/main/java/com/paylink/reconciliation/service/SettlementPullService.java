package com.paylink.reconciliation.service;

import com.paylink.reconciliation.config.ReconciliationProperties;
import com.paylink.reconciliation.domain.SettlementSource;
import com.paylink.reconciliation.port.SettlementSourcePort;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Pulls the settlement file of every configured biller and imports it. One biller failing never
 * stops the others.
 */
@Service
public class SettlementPullService {

    private static final Logger log = LoggerFactory.getLogger(SettlementPullService.class);

    private final ReconciliationProperties properties;
    private final SettlementSourcePort source;
    private final SettlementImportService importer;

    public SettlementPullService(
            ReconciliationProperties properties,
            SettlementSourcePort source,
            SettlementImportService importer) {
        this.properties = properties;
        this.source = source;
        this.importer = importer;
    }

    public PullSummary pull(LocalDate day) {
        int imported = 0;
        int failed = 0;
        for (ReconciliationProperties.Source configured : properties.sources()) {
            try {
                String content = source.fetch(configured.billerCode(), day);
                importer.importFile(configured.billerCode(), day, content, SettlementSource.PULL);
                imported++;
            } catch (RuntimeException failure) {
                failed++;
                log.error(
                        "Could not pull the settlement file of {} for {}",
                        configured.billerCode(),
                        day,
                        failure);
            }
        }
        return new PullSummary(imported, failed);
    }

    /** {@code imported} includes files that were already stored. */
    public record PullSummary(int imported, int failed) {}
}
