package com.paylink.payment.biller;

import com.paylink.payment.port.BillerCallRecorder;
import com.paylink.payment.port.BillerCallRecorder.BillerCall;
import com.paylink.payment.port.BillerGatewayPort;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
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
    private final BillerCallRecorder calls;

    public TimedBillerGateway(
            BillerGatewayPort delegate, long timeoutMillis, BillerCallRecorder calls) {
        this.delegate = delegate;
        this.timeoutMillis = timeoutMillis;
        this.calls = calls;
        this.executor = Executors.newFixedThreadPool(WORKERS, daemonThreads());
    }

    public TimedBillerGateway(BillerGatewayPort delegate, long timeoutMillis) {
        this(delegate, timeoutMillis, call -> {});
    }

    @Override
    public BillerPaymentResult submitPayment(
            UUID billerId, String reference, BigDecimal amount) {
        return call(
                () -> delegate.submitPayment(billerId, reference, amount),
                billerId, reference, "SUBMIT", amount);
    }

    @Override
    public BillerPaymentResult submitPayment(
            UUID billerId, UUID serviceId, String reference, BigDecimal amount, Map<String, String> customerInput) {
        return call(
                () -> delegate.submitPayment(billerId, serviceId, reference, amount, customerInput),
                billerId, reference, "SUBMIT", amount);
    }

    @Override
    public void validatePayment(UUID billerId, UUID serviceId, BigDecimal amount, Map<String, String> customerInput) {
        delegate.validatePayment(billerId, serviceId, amount, customerInput);
    }

    @Override
    public BillerPaymentResult queryStatus(UUID billerId, String reference) {
        return call(
                () -> delegate.queryStatus(billerId, reference),
                billerId, reference, "STATUS_QUERY", null);
    }

    private BillerPaymentResult call(
            Callable<BillerPaymentResult> request,
            UUID billerId,
            String reference,
            String operation,
            BigDecimal amount) {
        long started = System.nanoTime();
        Future<BillerPaymentResult> call = executor.submit(request);
        try {
            BillerPaymentResult result = call.get(timeoutMillis, TimeUnit.MILLISECONDS);
            record(billerId, reference, operation, result, elapsedMillis(started), amount);
            return result;
        } catch (TimeoutException e) {
            call.cancel(true);
            log.warn(
                    "Biller {} did not answer within {} ms for reference {}; payment stays UNKNOWN",
                    billerId,
                    timeoutMillis,
                    reference);
            BillerPaymentResult result = BillerPaymentResult.timeout(
                    "BILLER_TIMEOUT", "The biller did not respond; your payment is being checked.");
            record(billerId, reference, operation, result, (int) timeoutMillis, amount);
            return result;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            BillerPaymentResult result = BillerPaymentResult.timeout(
                    "BILLER_TIMEOUT", "The biller did not respond; your payment is being checked.");
            record(billerId, reference, operation, result, elapsedMillis(started), amount);
            return result;
        } catch (ExecutionException e) {
            record(
                    billerId,
                    reference,
                    operation,
                    new BillerPaymentResult(
                            BillerGatewayPort.BillerPaymentStatus.REFUSED,
                            null,
                            null,
                            "BILLER_ERROR"),
                    elapsedMillis(started),
                    amount);
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException("Biller call failed", cause);
        }
    }

    private void record(
            UUID billerId,
            String reference,
            String operation,
            BillerPaymentResult result,
            int durationMillis,
            BigDecimal amount) {
        calls.record(
                new BillerCall(
                        null,
                        reference,
                        operation,
                        result.status().name(),
                        result.failureCode(),
                        result.externalReference(),
                        amount,
                        durationMillis,
                        OffsetDateTime.now()));
    }

    private static int elapsedMillis(long started) {
        return (int) Math.max(0, (System.nanoTime() - started) / 1_000_000);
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
