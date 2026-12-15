package com.paylink.biller.integration.aquaco;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

class AquaCoGatewayTest {
    @Test
    void sendsXmlInquiryAndMapsTheWaterInvoice() throws Exception {
        HttpServer server = server(exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertThat(body).contains("<AccountNo>ACC-1</AccountNo>");
            respond(exchange, "<InquiryResponse><ResultCode>00</ResultCode><InvoiceRef>ACC-1</InvoiceRef>"
                    + "<DueAmount>250.00</DueAmount></InquiryResponse>");
        });
        try {
            var result = gateway(server, Duration.ofSeconds(2)).inquire(Map.of("accountNo", "ACC-1"));
            assertThat(result.billerCode()).isEqualTo("AQUACO");
            assertThat(result.billerReference()).isEqualTo("ACC-1");
            assertThat(result.amount()).isEqualByComparingTo("250.00");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void mapsProviderAmountRefusalToStableCustomerSafeCode() throws Exception {
        HttpServer server = server(exchange -> respond(exchange,
                "<PaymentResponse><ResultCode>12</ResultCode><TransactionNo>RAW-REF</TransactionNo>"
                        + "<Message>Amount above due</Message></PaymentResponse>"));
        try {
            BillerGateway.PaymentResult result = gateway(server, Duration.ofSeconds(2)).pay(
                    "PAY-123", new BigDecimal("250.01"), Map.of("accountNo", "ACC-1"));
            assertThat(result.status()).isEqualTo(BillerGateway.PaymentStatus.FAILED);
            assertThat(result.failureCode()).isEqualTo(BillerFailureCode.BILLER_REFUSED);
            assertThat(result.reason()).isEqualTo(BillerFailureCode.BILLER_REFUSED.customerMessage());
            assertThat(result.reason()).doesNotContain("Amount above due");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void requiresTransactionNumberForSuccessfulPayment() throws Exception {
        for (String transaction : new String[] {"", "<TransactionNo>  </TransactionNo>"}) {
            HttpServer server = server(exchange -> respond(exchange,
                    "<PaymentResponse><ResultCode>00</ResultCode>" + transaction + "</PaymentResponse>"));
            try {
                assertThatThrownBy(() -> gateway(server, Duration.ofSeconds(2)).pay(
                        "PAY-123", new BigDecimal("250.00"), Map.of("accountNo", "ACC-1")))
                        .isInstanceOf(BillerGatewayException.class)
                        .satisfies(error -> assertThat(((BillerGatewayException) error).failureCode())
                                .isEqualTo(BillerFailureCode.INVALID_BILLER_RESPONSE));
            } finally {
                server.stop(0);
            }
        }
    }

    @Test
    void completesPaymentWithTransactionNumber() throws Exception {
        HttpServer server = server(exchange -> respond(exchange,
                "<PaymentResponse><ResultCode>00</ResultCode><TransactionNo>AQUA-1</TransactionNo></PaymentResponse>"));
        try {
            var result = gateway(server, Duration.ofSeconds(2)).pay(
                    "PAY-123", new BigDecimal("250.00"), Map.of("accountNo", "ACC-1"));
            assertThat(result.status()).isEqualTo(BillerGateway.PaymentStatus.COMPLETED);
            assertThat(result.externalReference()).isEqualTo("AQUA-1");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void malformedXmlBecomesAStableInvalidResponse() throws Exception {
        HttpServer server = server(exchange -> respond(exchange, "<not-xml"));
        try {
            assertThatThrownBy(() -> gateway(server, Duration.ofSeconds(2)).inquire(Map.of("accountNo", "ACC-1")))
                    .isInstanceOf(BillerGatewayException.class)
                    .satisfies(error -> assertThat(((BillerGatewayException) error).failureCode())
                            .isEqualTo(BillerFailureCode.INVALID_BILLER_RESPONSE));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void requestTimeoutMapsToBillerTimeout() throws Exception {
        HttpServer server = server(exchange -> {
            try { Thread.sleep(300); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
            respond(exchange, "<InquiryResponse><ResultCode>00</ResultCode><InvoiceRef>ACC-1</InvoiceRef>"
                    + "<DueAmount>250.00</DueAmount></InquiryResponse>");
        });
        try {
            assertThatThrownBy(() -> gateway(server, Duration.ofMillis(50)).inquire(Map.of("accountNo", "ACC-1")))
                    .isInstanceOf(BillerTimeoutException.class);
        } finally {
            server.stop(0);
        }
    }

    private static HttpServer server(com.sun.net.httpserver.HttpHandler handler) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/soap/inquiry", handler);
        server.createContext("/soap/payment", handler);
        server.start();
        return server;
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, String body) throws java.io.IOException {
        byte[] bytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private static AquaCoGateway gateway(HttpServer server, Duration timeout) {
        return new AquaCoGateway(new AquaCoProperties(
                URI.create("http://127.0.0.1:" + server.getAddress().getPort()), timeout));
    }
}
