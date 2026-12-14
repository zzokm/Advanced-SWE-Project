package com.paylink.biller.integration.topupnet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class TopUpNetGatewayTest {
    @Test
    void sendsTheApprovedPaymentRequestAndMapsAcceptedResponse() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/payments", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            respond(exchange, 202, "{\"status\":\"ACCEPTED\",\"providerReference\":\"TOPUP-1\"}");
        });
        server.start();
        try {
            var gateway = gateway(server);
            var result = gateway.pay("PAY-123", new BigDecimal("50.00"), Map.of("mobileNumber", "01012345678"));
            assertThat(requestBody.get()).contains("\"paymentReference\":\"PAY-123\"")
                    .contains("\"mobileNumber\":\"01012345678\"")
                    .contains("\"amount\":\"50.00\"");
            assertThat(result.status()).isEqualTo(com.paylink.biller.integration.BillerGateway.PaymentStatus.ACCEPTED);
            assertThat(result.externalReference()).isEqualTo("TOPUP-1");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void quotesTheRequestedMobileTopUpAmountWithoutFloatingPoint() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        try {
            var result = gateway(server).inquire(Map.of("mobileNumber", "01012345678", "amount", "50.00"));
            assertThat(result.amount()).isEqualByComparingTo("50.00");
            assertThat(result.billerReference()).isEqualTo("01012345678");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void rejectsAnInvalidAcceptedResponse() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/payments", exchange -> respond(exchange, 202, "{\"status\":\"MAYBE\"}"));
        server.start();
        try {
            assertThatThrownBy(() -> gateway(server).pay(
                    "PAY-123", new BigDecimal("50.00"), Map.of("mobileNumber", "01012345678")))
                    .isInstanceOf(com.paylink.biller.integration.BillerGatewayException.class);
        } finally {
            server.stop(0);
        }
    }

    private static TopUpNetGateway gateway(HttpServer server) {
        return new TopUpNetGateway(new TopUpNetProperties(
                URI.create("http://127.0.0.1:" + server.getAddress().getPort()), Duration.ofSeconds(2)),
                new ObjectMapper());
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String body)
            throws java.io.IOException {
        byte[] bytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
