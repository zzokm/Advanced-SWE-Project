package com.paylink.payment.worker;

import com.paylink.payment.service.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Re-queries UNKNOWN payments at 1, 5 and 15 minutes (FR-13, section 2.6). The schedule itself is
 * only a wake-up; PaymentService decides which payments are actually due.
 */
@Component
@ConditionalOnProperty(
        name = "paylink.payment.retry-scheduler-enabled",
        havingValue = "true",
        matchIfMissing = true)
public class PaymentRetryScheduler {

    private static final Logger log = LoggerFactory.getLogger(PaymentRetryScheduler.class);

    private final PaymentService payments;
    private final int batchSize;

    public PaymentRetryScheduler(
            PaymentService payments,
            @Value("${paylink.payment.retry-batch-size:50}") int batchSize) {
        this.payments = payments;
        this.batchSize = batchSize;
    }

    @Scheduled(
            fixedDelayString = "${paylink.payment.retry-scan-ms:30000}",
            initialDelayString = "${paylink.payment.retry-initial-delay-ms:30000}")
    public void retryDuePayments() {
        int processed = payments.retryDueUnknown(batchSize);
        if (processed > 0) {
            log.info("Retried {} UNKNOWN payment(s)", processed);
        }
    }
}
