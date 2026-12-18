package com.paylink.payment.fees;

import com.paylink.payment.port.PaymentCompletionListener;
import com.paylink.preview.PreviewSeedService;
import com.paylink.payment.port.PaymentRepositoryPort;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Repairs fee income and agent commission that are missing after a payment completed. The ledger
 * is the source of truth: a COMPLETED payment with a fee but no FEE_INCOME line (or, for an agent
 * payment, no COMMISSION_CREDIT line) has not been accounted for yet. It survives restarts because
 * it keeps no state of its own.
 */
@Component
@ConditionalOnProperty(
        name = "paylink.accounting.recovery-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class AccountingRecoveryJob {

    private static final Logger log = LoggerFactory.getLogger(AccountingRecoveryJob.class);

    private static final String MISSING_ACCOUNTING =
            "select p.id from payments p where p.state = 'COMPLETED' and p.fee_amount > 0 and p.wallet_id <> ? and ("
                    + "not exists (select 1 from ledger_entries l"
                    + " where l.correlation_id = cast(p.id as varchar)"
                    + " and l.entry_type = 'FEE_INCOME')"
                    + " or (p.agent_id is not null and not exists (select 1 from ledger_entries l"
                    + " where l.correlation_id = cast(p.id as varchar)"
                    + " and l.entry_type = 'COMMISSION_CREDIT')))"
                    + " order by p.updated_at limit ?";

    private final JdbcTemplate jdbc;
    private final PaymentRepositoryPort payments;
    private final PaymentCompletionListener accounting;
    private final int batchSize;

    public AccountingRecoveryJob(
            JdbcTemplate jdbc,
            PaymentRepositoryPort payments,
            PaymentCompletionListener accounting,
            @Value("${paylink.accounting.recovery-batch-size:100}") int batchSize) {
        this.jdbc = jdbc;
        this.payments = payments;
        this.accounting = accounting;
        this.batchSize = batchSize;
    }

    @Scheduled(
            fixedDelayString = "${paylink.accounting.recovery-scan-ms:60000}",
            initialDelayString = "${paylink.accounting.recovery-initial-delay-ms:60000}")
    public void scheduledRun() {
        int repaired = recover();
        if (repaired > 0) {
            log.info("Completed accounting for {} payment(s)", repaired);
        }
    }

    /** Returns how many payments were repaired. One failing payment does not stop the others. */
    public int recover() {
        List<UUID> ids = jdbc.queryForList(
                MISSING_ACCOUNTING, UUID.class, PreviewSeedService.PREVIEW_WALLET_ID, batchSize);
        int repaired = 0;
        for (UUID id : ids) {
            try {
                payments.findById(id).ifPresent(accounting::onCompleted);
                repaired++;
            } catch (RuntimeException e) {
                log.warn("Accounting for payment {} is still incomplete: {}", id, e.getMessage());
            }
        }
        return repaired;
    }
}
