package com.paylink.reconciliation.worker;

import com.paylink.reconciliation.service.ReconciliationService;
import com.paylink.reconciliation.service.SettlementPullService;
import java.time.LocalDate;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Nightly reconciliation: pulls yesterday's settlement files, then compares any file still
 * waiting, for example one whose event was lost. Scheduling is enabled by the Payment module.
 */
@Component
@ConditionalOnProperty(
        name = "paylink.reconciliation.scheduler-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class ReconciliationScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationScheduler.class);
    private static final ZoneId CAIRO = ZoneId.of("Africa/Cairo");

    private final SettlementPullService pull;
    private final ReconciliationService reconciliation;

    public ReconciliationScheduler(SettlementPullService pull, ReconciliationService reconciliation) {
        this.pull = pull;
        this.reconciliation = reconciliation;
    }

    @Scheduled(cron = "${paylink.reconciliation.cron:0 0 1 * * *}", zone = "Africa/Cairo")
    public void run() {
        LocalDate yesterday = LocalDate.now(CAIRO).minusDays(1);
        SettlementPullService.PullSummary summary = pull.pull(yesterday);
        int swept = reconciliation.reconcilePending();
        log.info(
                "Nightly reconciliation for {}: {} file(s) pulled, {} failed, {} compared",
                yesterday,
                summary.imported(),
                summary.failed(),
                swept);
    }
}
