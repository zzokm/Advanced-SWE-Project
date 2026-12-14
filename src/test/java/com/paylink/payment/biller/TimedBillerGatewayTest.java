package com.paylink.payment.biller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.payment.port.BillerGatewayPort;
import com.paylink.payment.port.BillerGatewayPort.BillerPaymentResult;
import com.paylink.payment.port.BillerGatewayPort.BillerPaymentStatus;
import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Section 2.6: a live biller that does not answer in 10 seconds makes the payment UNKNOWN. */
class TimedBillerGatewayTest {

    private static final UUID BILLER = UUID.fromString("44444444-4444-4444-4444-444444444444");

    @Test
    void aSlowBillerReturnsTimeoutInsteadOfBlockingThePayment() {
        TimedBillerGateway gateway =
                new TimedBillerGateway(
                        (billerId, reference, amount) -> {
                            sleep(2000);
                            return BillerPaymentResult.confirmed("TOO-LATE");
                        },
                        100);
        try {
            long started = System.nanoTime();

            BillerPaymentResult result = gateway.submitPayment(BILLER, "PAY-1", amount());

            long elapsedMillis = (System.nanoTime() - started) / 1_000_000;
            assertThat(result.status()).isEqualTo(BillerPaymentStatus.TIMEOUT);
            assertThat(result.failureCode()).isEqualTo("BILLER_TIMEOUT");
            assertThat(result.reason()).contains("being checked");
            assertThat(elapsedMillis).isLessThan(1500);
        } finally {
            gateway.destroy();
        }
    }

    @Test
    void aFastBillerAnswerIsPassedThroughUnchanged() {
        TimedBillerGateway gateway =
                new TimedBillerGateway(
                        (billerId, reference, amount) ->
                                BillerPaymentResult.confirmed("EXT-" + reference),
                        1000);
        try {
            BillerPaymentResult result = gateway.submitPayment(BILLER, "PAY-1", amount());

            assertThat(result.status()).isEqualTo(BillerPaymentStatus.CONFIRMED);
            assertThat(result.externalReference()).isEqualTo("EXT-PAY-1");
        } finally {
            gateway.destroy();
        }
    }

    @Test
    void anAdapterFailureIsNotHiddenAsATimeout() {
        TimedBillerGateway gateway =
                new TimedBillerGateway(
                        (billerId, reference, amount) -> {
                            throw new IllegalStateException("bad request");
                        },
                        1000);
        try {
            assertThatThrownBy(() -> gateway.submitPayment(BILLER, "PAY-1", amount()))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("bad request");
        } finally {
            gateway.destroy();
        }
    }

    @Test
    void theDelegateIsCalledOnce() {
        AtomicInteger calls = new AtomicInteger();
        BillerGatewayPort delegate =
                (billerId, reference, amount) -> {
                    calls.incrementAndGet();
                    return BillerPaymentResult.refused("AQUACO_REFUSED");
                };
        TimedBillerGateway gateway = new TimedBillerGateway(delegate, 1000);
        try {
            BillerPaymentResult result = gateway.submitPayment(BILLER, "PAY-1", amount());

            assertThat(result.status()).isEqualTo(BillerPaymentStatus.REFUSED);
            assertThat(calls.get()).isEqualTo(1);
        } finally {
            gateway.destroy();
        }
    }

    private BigDecimal amount() {
        return new BigDecimal("350.00");
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
