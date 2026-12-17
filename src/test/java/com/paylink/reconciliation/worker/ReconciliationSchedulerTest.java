package com.paylink.reconciliation.worker;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.paylink.reconciliation.service.ReconciliationService;
import com.paylink.reconciliation.service.SettlementPullService;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The nightly run pulls yesterday's files (Africa/Cairo) and then sweeps pending ones. */
class ReconciliationSchedulerTest {

    @Test
    @DisplayName("The nightly run pulls yesterday and sweeps files that are still waiting")
    void nightlyRun() {
        SettlementPullService pull = mock(SettlementPullService.class);
        ReconciliationService reconciliation = mock(ReconciliationService.class);
        LocalDate yesterday = LocalDate.now(ZoneId.of("Africa/Cairo")).minusDays(1);
        when(pull.pull(yesterday)).thenReturn(new SettlementPullService.PullSummary(1, 0));

        new ReconciliationScheduler(pull, reconciliation).run();

        verify(pull).pull(yesterday);
        verify(reconciliation).reconcilePending();
    }
}
