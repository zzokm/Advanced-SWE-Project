package com.paylink.biller.integration.electroco;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.biller.integration.BillerFailureCode;
import com.paylink.biller.integration.BillerGateway;
import com.paylink.biller.integration.BillerGatewayException;
import com.paylink.biller.integration.BillerTimeoutException;
import com.sun.net.httpserver.HttpServer;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class ElectroCoGatewayTest {
    @Test
    void v2SignsInquiryPaymentAndStatusWithExactPiasters() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var requests = new java.util.concurrent.LinkedBlockingQueue<String[]>();
        server.createContext("/api/", exchange -> {
            requests.add(new String[] {exchange.getRequestURI().getPath(),
                    exchange.getRequestHeaders().getFirst("X-ElectroCo-Signature"),
                    new String(exchange.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)});
            String response = exchange.getRequestURI().getPath().equals("/api/inquiries")
                    ? "{\"billerReference\":\"ELEC-M-1\",\"amount\":\"350.00\",\"currency\":\"EGP\"}"
                    : "{\"status\":\"PAID\",\"externalReference\":\"E-1\"}";
            byte[] bytes = response.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        try {
            var mapper = new ObjectMapper();
            var gateway = new ElectroCoGateway(RestClient.builder(),
                    new ElectroCoProperties(URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                            Duration.ofSeconds(2), "v2", "test-key"), mapper);
            String reference = "PAY-11111111-1111-1111-1111-111111111111";
            gateway.inquire(Map.of("meterNumber", "M-1"));
            gateway.pay(reference, new BigDecimal("350.00"), Map.of("meterNumber", "M-1"));
            assertThat(gateway.queryStatus(reference)).isEqualTo(BillerGateway.PaymentStatus.COMPLETED);
            String[] inquiry = requests.remove();
            assertThat(inquiry[1]).isEqualTo("44150f7702789b09c2ce5a590761af50564c81f32f6be47a313bcaec061ebbdf");
            assertThat(mapper.readTree(inquiry[2]).get("meterId").asText()).isEqualTo("M-1");
            String[] payment = requests.remove();
            assertThat(payment[1]).isEqualTo("a583a6afc27f09906aa70360f9576500142d6f8052d617989530a40edc95cf66");
            var json = mapper.readTree(payment[2]);
            assertThat(json.get("amountPiasters").asInt()).isEqualTo(35000);
            assertThat(json.get("paymentReference").asText()).isEqualTo(reference);
            assertThat(json.has("amount")).isFalse();
            assertThat(requests.remove()[1]).isNotBlank();
            assertThatThrownBy(() -> gateway.pay(reference, new BigDecimal("1.001"), Map.of("meterNumber", "M-1")))
                    .isInstanceOf(ArithmeticException.class);
            assertThat(requests).isEmpty();
        } finally {
            server.stop(0);
        }
    }

    @Test
    void v2RequiresSigningKey() {
        var gateway = new ElectroCoGateway(RestClient.builder(),
                new ElectroCoProperties(URI.create("http://127.0.0.1:1"), Duration.ofSeconds(1), "v2", ""),
                new ObjectMapper());
        assertThatThrownBy(() -> gateway.inquire(Map.of("meterNumber", "M-1")))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("signing key");
    }

    @Test
    void mapsProviderRefusalToStableCodeAndCustomerSafeReason() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/payments", exchange -> {
            byte[] body = "{\"status\":\"FAILED\",\"externalReference\":\"E-1\",\"reason\":\"ELEC-42\"}"
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            ElectroCoGateway gateway = gateway(server, Duration.ofSeconds(2));
            BillerGateway.PaymentResult result = gateway.pay(
                    "PAY-11111111-1111-1111-1111-111111111111", new BigDecimal("350.00"),
                    Map.of("meterNumber", "123456"));

            assertThat(result.status()).isEqualTo(BillerGateway.PaymentStatus.FAILED);
            assertThat(result.failureCode()).isEqualTo(BillerFailureCode.BILLER_REFUSED);
            assertThat(result.reason()).isEqualTo("The biller declined this payment.");
            assertThat(result.reason()).doesNotContain("ELEC-42");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void mapsUnrecognizedProviderOutcomeToIndeterminateSafeCode() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/payments", exchange -> {
            byte[] body = "{\"status\":\"SOME_NEW_VALUE\",\"externalReference\":\"E-1\",\"reason\":\"RAW\"}"
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            BillerGateway.PaymentResult result = gateway(server, Duration.ofSeconds(2)).pay(
                    "PAY-11111111-1111-1111-1111-111111111111", new BigDecimal("350.00"),
                    Map.of("meterNumber", "123456"));
            assertThat(result.status()).isEqualTo(BillerGateway.PaymentStatus.UNKNOWN);
            assertThat(result.failureCode()).isEqualTo(BillerFailureCode.INVALID_BILLER_RESPONSE);
            assertThat(result.reason()).contains("being checked").doesNotContain("RAW");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void usesStableTimeoutCodeAndReason() {
        BillerTimeoutException exception = new BillerTimeoutException("ELECTROCO", new RuntimeException());
        assertThat(exception.failureCode()).isEqualTo(BillerFailureCode.BILLER_TIMEOUT);
        assertThat(exception.getMessage()).contains("being checked");
    }

    @Test
    void realHttpRequestTimeoutMapsToBillerTimeoutException() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/inquiries", exchange -> {
            try {
                Thread.sleep(250);
                byte[] body = "{\"billerReference\":\"ELEC-1\",\"amount\":\"350.00\",\"currency\":\"EGP\"}"
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });
        server.start();
        try {
            assertThatThrownBy(() -> gateway(server, Duration.ofMillis(50)).inquire(Map.of("meterNumber", "M-1")))
                    .isInstanceOf(BillerTimeoutException.class);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void gatewayTimeoutResponseMapsToBillerTimeoutException() throws Exception {
        assertTimeoutStatus(504);
    }

    @Test
    void requestTimeoutResponseMapsToBillerTimeoutException() throws Exception {
        assertTimeoutStatus(408);
    }

    @Test
    void gatewayErrorsDoNotExposeProviderResponseText() {
        BillerGatewayException exception = new BillerGatewayException(
                BillerFailureCode.BILLER_ERROR, new RuntimeException("raw provider body"));
        assertThat(exception.failureCode()).isEqualTo(BillerFailureCode.BILLER_ERROR);
        assertThat(exception.getMessage()).doesNotContain("raw provider body");
    }

    private static ElectroCoGateway gateway(HttpServer server, Duration timeout) {
        return new ElectroCoGateway(RestClient.builder(),
                new ElectroCoProperties(URI.create("http://127.0.0.1:" + server.getAddress().getPort()), timeout),
                new ObjectMapper());
    }

    private static void assertTimeoutStatus(int statusCode) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/inquiries", exchange -> {
            exchange.sendResponseHeaders(statusCode, -1);
            exchange.close();
        });
        server.start();
        try {
            assertThatThrownBy(() -> gateway(server, Duration.ofSeconds(2)).inquire(Map.of("meterNumber", "M-1")))
                    .isInstanceOf(BillerTimeoutException.class);
        } finally {
            server.stop(0);
        }
    }
}
