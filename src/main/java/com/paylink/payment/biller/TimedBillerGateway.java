package com.paylink.payment.biller;

import com.paylink.payment.port.BillerGatewayPort;
import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;

/**
 * Enforces the 10-second biller timeout from section 2.6 on top of any {@link BillerGatewayPort}.
 *
 * <p>The payment flow must not wait on a slow biller: after the timeout the payment becomes
 * {@code UNKNOWN} and the money stays held until a callback, a retry or reconciliation says what
 * happened (hard case #2). Wrapping the port means every biller gets the same guarantee without
 * repeating the logic in each adapter.
 *
 * <p>Limitation: a call that ignores interruption keeps its worker thread until it returns, so the
 * real adapters must also set an HTTP connect/read timeout. This guard is the last line of defence,
 * not a replacement.
 */
public class TimedBillerGateway implements BillerGatewayPort, DisposableBean {

    private static final Logger log = LoggerFactory.getLogger(TimedBillerGateway.class);
    private static final int WORKERS = 4;

    private final BillerGatewayPort delegate;
    private final long timeoutMillis;
    private final ExecutorService executor;

    public TimedBillerGateway(BillerGatewayPort delegate, long timeoutMillis) {
        this.delegate = delegate;
        this.timeoutMillis = timeoutMillis;
        this.executor = Executors.newFixedThreadPool(WORKERS, daemonThreads());
    }

    @Override
    public BillerPaymentResult submitPayment(
            UUID billerId, String reference, BigDecimal amount) {
        return call(() -> delegate.submitPayment(billerId, reference, amount), billerId, reference);
    }

    @Override
    public BillerPaymentResult submitPayment(
            UUID billerId, UUID serviceId, String reference, BigDecimal amount, Map<String, String> customerInput) {
        return call(() -> delegate.submitPayment(billerId, serviceId, reference, amount, customerInput),
                billerId, reference);
    }

    @Override
    public void validatePayment(UUID billerId, UUID serviceId, BigDecimal amount, Map<String, String> customerInput) {
        delegate.validatePayment(billerId, serviceId, amount, customerInput);
    }

    @Override
    public BillerPaymentResult queryStatus(UUID billerId, String reference) {
        return call(() -> delegate.queryStatus(billerId, reference), billerId, reference);
    }

    private BillerPaymentResult call(Callable<BillerPaymentResult> request, UUID billerId, String reference) {
        Future<BillerPaymentResult> call = executor.submit(request);
        try {
            return call.get(timeoutMillis, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            call.cancel(true);
            log.warn(
                    "Biller {} did not answer within {} ms for reference {}; payment stays UNKNOWN",
                    billerId,
                    timeoutMillis,
                    reference);
            return BillerPaymentResult.timeout(
                    "BILLER_TIMEOUT", "The biller did not respond; your payment is being checked.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return BillerPaymentResult.timeout(
                    "BILLER_TIMEOUT", "The biller did not respond; your payment is being checked.");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException("Biller call failed", cause);
        }
    }

    @Override
    public void destroy() {
        executor.shutdownNow();
    }

    private static ThreadFactory daemonThreads() {
        AtomicInteger counter = new AtomicInteger();
        return runnable -> {
            Thread thread = new Thread(runnable, "biller-call-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }
}
