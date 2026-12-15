package com.paylink.reconciliation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.paylink.common.events.EventPublisher;
import com.paylink.reconciliation.config.ReconciliationProperties;
import com.paylink.reconciliation.persistence.SettlementFileRepository;
import com.paylink.reconciliation.port.SettlementFetchException;
import com.paylink.reconciliation.port.SettlementSourcePort;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

/** The nightly pull imports every configured biller and isolates failures. */
@SpringBootTest
class SettlementPullServiceTest {

    private static final LocalDate DAY = LocalDate.parse("2026-12-13");
    private static final String FILE =
            "payment_reference,biller_reference,amount,paid_at\n"
                    + "PAY-1,ELEC-PAY-1,350.00,2026-12-13T14:03:11+02:00\n";

    @Autowired SettlementImportService importer;
    @Autowired SettlementFileRepository files;
    @MockBean EventPublisher events;

    private final SettlementSourcePort source = mock(SettlementSourcePort.class);

    private SettlementPullService serviceFor(String... billerCodes) {
        List<ReconciliationProperties.Source> sources =
                java.util.Arrays.stream(billerCodes)
                        .map(code -> new ReconciliationProperties.Source(code, URI.create("http://localhost")))
                        .toList();
        return new SettlementPullService(new ReconciliationProperties(sources), source, importer);
    }

    private static String newBiller() {
        return "B-" + UUID.randomUUID();
    }

    @Test
    @DisplayName("Every configured biller's file is fetched and imported")
    void importsEveryConfiguredBiller() {
        String first = newBiller();
        String second = newBiller();
        when(source.fetch(first, DAY)).thenReturn(FILE);
        when(source.fetch(second, DAY)).thenReturn(FILE);

        SettlementPullService.PullSummary summary = serviceFor(first, second).pull(DAY);

        assertThat(summary.imported()).isEqualTo(2);
        assertThat(summary.failed()).isZero();
        assertThat(files.findByBillerCodeAndSettlementDate(first, DAY)).isPresent();
        assertThat(files.findByBillerCodeAndSettlementDate(second, DAY)).isPresent();
    }

    @Test
    @DisplayName("A biller that cannot be reached does not stop the others")
    void oneFailureDoesNotStopTheOthers() {
        String down = newBiller();
        String up = newBiller();
        when(source.fetch(down, DAY)).thenThrow(new SettlementFetchException("biller down"));
        when(source.fetch(up, DAY)).thenReturn(FILE);

        SettlementPullService.PullSummary summary = serviceFor(down, up).pull(DAY);

        assertThat(summary.imported()).isEqualTo(1);
        assertThat(summary.failed()).isEqualTo(1);
        assertThat(files.findByBillerCodeAndSettlementDate(down, DAY)).isEmpty();
        assertThat(files.findByBillerCodeAndSettlementDate(up, DAY)).isPresent();
    }

    @Test
    @DisplayName("A malformed file is counted as failed and stores nothing")
    void malformedFileIsCountedAsFailed() {
        String biller = newBiller();
        when(source.fetch(biller, DAY)).thenReturn("garbage");

        SettlementPullService.PullSummary summary = serviceFor(biller).pull(DAY);

        assertThat(summary.imported()).isZero();
        assertThat(summary.failed()).isEqualTo(1);
        assertThat(files.findByBillerCodeAndSettlementDate(biller, DAY)).isEmpty();
    }
}
