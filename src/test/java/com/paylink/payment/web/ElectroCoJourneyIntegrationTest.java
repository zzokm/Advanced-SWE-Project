package com.paylink.payment.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import com.paylink.payment.port.FeeCalculationPort;
import java.net.InetSocketAddress;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Full API/database smoke journey for FR-1, FR-4, FR-8, FR-9 and the ElectroCo bridge. */
@SpringBootTest(properties = {
    "paylink.billers.integration.enabled=true"
})
@AutoConfigureMockMvc
@Import(ElectroCoJourneyIntegrationTest.JourneyFeeConfiguration.class)
class ElectroCoJourneyIntegrationTest {
    private static final UUID BILLER_ID = UUID.fromString("3f4f3af2-63b5-4ad4-9bb0-000000000001");
    private static final UUID SERVICE_ID = UUID.fromString("3f4f3af2-63b5-4ad4-9bb0-000000000002");
    private static final UUID AQUA_BILLER_ID = UUID.fromString("3f4f3af2-63b5-4ad4-9bb0-000000000003");
    private static final UUID AQUA_SERVICE_ID = UUID.fromString("3f4f3af2-63b5-4ad4-9bb0-000000000004");
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final AtomicBoolean electroCoUnavailable = new AtomicBoolean();
    private static final AtomicReference<String> lastPaymentBody = new AtomicReference<>();
    private static final HttpServer BILLER = startBiller();
    private static final HttpServer AQUA = startAqua();

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @TestConfiguration(proxyBeanMethods = false)
    static class JourneyFeeConfiguration {
        @Bean @Primary FeeCalculationPort journeyFees() {
            return (billerId, serviceId, amount) -> new BigDecimal("2.50");
        }
    }

    @DynamicPropertySource
    static void billerProperties(DynamicPropertyRegistry properties) {
        properties.add("paylink.billers.electroco.base-url", () -> "http://127.0.0.1:" + BILLER.getAddress().getPort());
        properties.add("paylink.billers.electroco.timeout", () -> "2s");
        properties.add("paylink.billers.aquaco.base-url", () -> "http://127.0.0.1:" + AQUA.getAddress().getPort());
        properties.add("paylink.billers.aquaco.timeout", () -> "2s");
    }

    @BeforeEach
    void seedCatalog() {
        jdbc.execute("CREATE TABLE IF NOT EXISTS billers (id UUID PRIMARY KEY, code VARCHAR(50) UNIQUE NOT NULL, "
                + "name VARCHAR(255) NOT NULL, protocol VARCHAR(50) NOT NULL, is_active BOOLEAN NOT NULL)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS services (id UUID PRIMARY KEY, biller_id UUID NOT NULL, "
                + "name VARCHAR(255) NOT NULL, service_type VARCHAR(50) NOT NULL, min_amount DECIMAL(18,2) NOT NULL, "
                + "max_amount DECIMAL(18,2) NOT NULL, is_active BOOLEAN NOT NULL)");
        jdbc.execute("CREATE TABLE IF NOT EXISTS biller_input_fields (id UUID PRIMARY KEY, service_id UUID NOT NULL, "
                + "field_name VARCHAR(100) NOT NULL, label VARCHAR(255) NOT NULL, field_type VARCHAR(50) NOT NULL, "
                + "is_required BOOLEAN NOT NULL, validation_regex VARCHAR(500))");
        jdbc.update("MERGE INTO billers (id,code,name,protocol,is_active) KEY(id) VALUES (?,?,?,?,?)",
                BILLER_ID, "ELECTROCO", "ElectroCo", "REST_JSON", true);
        jdbc.update("MERGE INTO services (id,biller_id,name,service_type,min_amount,max_amount,is_active) KEY(id) "
                        + "VALUES (?,?,?,?,?,?,?)",
                SERVICE_ID, BILLER_ID, "Electricity bill", "ELECTRICITY", "5.00", "10000.00", true);
        jdbc.update("MERGE INTO billers (id,code,name,protocol,is_active) KEY(id) VALUES (?,?,?,?,?)",
                AQUA_BILLER_ID, "AQUACO", "AquaCo", "SOAP_XML", true);
        jdbc.update("MERGE INTO services (id,biller_id,name,service_type,min_amount,max_amount,is_active) KEY(id) "
                        + "VALUES (?,?,?,?,?,?,?)",
                AQUA_SERVICE_ID, AQUA_BILLER_ID, "Water bill", "WATER", "5.00", "10000.00", true);
        jdbc.update("DELETE FROM biller_input_fields WHERE service_id = ?", SERVICE_ID);
        jdbc.update("DELETE FROM biller_input_fields WHERE service_id = ?", AQUA_SERVICE_ID);
        jdbc.update("INSERT INTO biller_input_fields (id,service_id,field_name,label,field_type,is_required) "
                        + "VALUES (?,?,?,?,?,?)",
                UUID.randomUUID(), SERVICE_ID, "meterNumber", "Meter number", "TEXT", true);
        jdbc.update("INSERT INTO biller_input_fields (id,service_id,field_name,label,field_type,is_required) "
                        + "VALUES (?,?,?,?,?,?)",
                UUID.randomUUID(), AQUA_SERVICE_ID, "accountNo", "Account number", "TEXT", true);
        electroCoUnavailable.set(false);
        lastPaymentBody.set(null);
    }

    @AfterAll
    static void stopBiller() {
        BILLER.stop(0);
        AQUA.stop(0);
    }

    @Test
    void registerTopUpInquireAndPayAgainstElectroCo() throws Exception {
        JsonNode customer = postJson("/api/v1/customers", "{\"name\":\"Journey Test\",\"phone\":\"01112345678\"}");
        String wallet = customer.get("walletId").asText();

        mvc.perform(post("/api/v1/wallets/{wallet}/top-ups", wallet)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":\"500.00\",\"method\":\"CARD\","
                                + "\"reference\":\"journey-" + UUID.randomUUID() + "\",\"cardToken\":\"tok_ok\"}"))
                .andExpect(status().isOk());

        JsonNode inquiry = postJson("/api/v1/payments/inquiry", "{\"customerId\":\"" + customer.get("customerId").asText()
                + "\",\"billerId\":\"" + BILLER_ID + "\",\"serviceId\":\"" + SERVICE_ID
                + "\",\"customerReference\":\"METER-123\"}");
        assertThat(new BigDecimal(inquiry.get("billAmount").asText())).isEqualByComparingTo("350.00");
        assertThat(new BigDecimal(inquiry.get("feeAmount").asText())).isEqualByComparingTo("2.50");

        JsonNode payment = postJson("/api/v1/payments", "{\"customerId\":\"" + customer.get("customerId").asText()
                + "\",\"walletId\":\"" + wallet + "\",\"billerId\":\"" + BILLER_ID
                + "\",\"serviceId\":\"" + SERVICE_ID + "\",\"billAmount\":\"350.00\","
                + "\"customerInput\":{\"meterNumber\":\"METER-123\"}}", "journey-" + UUID.randomUUID());
        assertThat(payment.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(new BigDecimal(JSON.readTree(lastPaymentBody.get()).get("amount").asText()))
                .isEqualByComparingTo("350.00");

        JsonNode balance = JSON.readTree(mvc.perform(get("/api/v1/wallets/{wallet}/balance", wallet))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        assertThat(balance.get("available").asText()).isEqualTo("147.50");
        assertThat(balance.get("held").asText()).isEqualTo("0.00");
    }

    @Test
    void unavailableElectroCoDoesNotPreventAquaCoPayment() throws Exception {
        JsonNode customer = postJson("/api/v1/customers", "{\"name\":\"Resilience Test\",\"phone\":\"01112345679\"}");
        String customerId = customer.get("customerId").asText();
        String walletId = customer.get("walletId").asText();

        mvc.perform(post("/api/v1/wallets/{wallet}/top-ups", walletId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":\"500.00\",\"method\":\"CARD\","
                                + "\"reference\":\"resilience-" + UUID.randomUUID() + "\",\"cardToken\":\"tok_ok\"}"))
                .andExpect(status().isOk());

        electroCoUnavailable.set(true);
        mvc.perform(post("/api/v1/payments/inquiry")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerId\":\"" + customerId + "\",\"billerId\":\"" + BILLER_ID
                                + "\",\"serviceId\":\"" + SERVICE_ID
                                + "\",\"customerReference\":\"METER-123\"}"))
                .andExpect(status().isBadGateway());

        JsonNode aquaInquiry = postJson("/api/v1/payments/inquiry", "{\"customerId\":\"" + customerId
                + "\",\"billerId\":\"" + AQUA_BILLER_ID + "\",\"serviceId\":\"" + AQUA_SERVICE_ID
                + "\",\"customerInput\":{\"accountNo\":\"ACC-123\"}}");
        assertThat(new BigDecimal(aquaInquiry.get("billAmount").asText())).isEqualByComparingTo("250.00");

        JsonNode aquaPayment = postJson("/api/v1/payments", "{\"customerId\":\"" + customerId
                + "\",\"walletId\":\"" + walletId + "\",\"billerId\":\"" + AQUA_BILLER_ID
                + "\",\"serviceId\":\"" + AQUA_SERVICE_ID + "\",\"billAmount\":\"250.00\","
                + "\"customerInput\":{\"accountNo\":\"ACC-123\"}}", "resilience-" + UUID.randomUUID());
        assertThat(aquaPayment.get("status").asText()).isEqualTo("COMPLETED");

        JsonNode balance = JSON.readTree(mvc.perform(get("/api/v1/wallets/{wallet}/balance", walletId))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        assertThat(balance.get("available").asText()).isEqualTo("247.50");
        assertThat(balance.get("held").asText()).isEqualTo("0.00");
    }

    private JsonNode postJson(String path, String body) throws Exception {
        return postJson(path, body, null);
    }

    private JsonNode postJson(String path, String body, String idempotencyKey) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON).content(body);
        if (idempotencyKey != null) request.header("Idempotency-Key", idempotencyKey);
        var result = mvc.perform(request).andReturn();
        if (result.getResponse().getStatus() >= 400) {
            throw new AssertionError("Request failed with " + result.getResponse().getStatus() + ": "
                    + result.getResponse().getContentAsString());
        }
        return JSON.readTree(result.getResponse().getContentAsByteArray());
    }

    private static HttpServer startBiller() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/inquiries", exchange -> {
                exchange.getRequestBody().readAllBytes();
                if (electroCoUnavailable.get()) {
                    respond(exchange, 503, "");
                    return;
                }
                respond(exchange, "{\"billerReference\":\"ELEC-METER-123\",\"amount\":350.00,"
                        + "\"currency\":\"EGP\",\"description\":\"Electricity bill\"}");
            });
            server.createContext("/api/payments", exchange -> {
                lastPaymentBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                respond(exchange, "{\"status\":\"PAID\",\"externalReference\":\"ELEC-PAY-1\"}");
            });
            server.start();
            return server;
        } catch (Exception ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    private static HttpServer startAqua() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/soap/inquiry", exchange -> {
                exchange.getRequestBody().readAllBytes();
                respondXml(exchange, "<InquiryResponse><ResultCode>00</ResultCode>"
                        + "<InvoiceRef>AQUA-INV-1</InvoiceRef><DueAmount>250.00</DueAmount></InquiryResponse>");
            });
            server.createContext("/soap/payment", exchange -> {
                exchange.getRequestBody().readAllBytes();
                respondXml(exchange, "<PaymentResponse><ResultCode>00</ResultCode>"
                        + "<TransactionNo>AQUA-TXN-1</TransactionNo></PaymentResponse>");
            });
            server.start();
            return server;
        } catch (Exception ex) {
            throw new ExceptionInInitializerError(ex);
        }
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, String body) throws java.io.IOException {
        respond(exchange, 200, "application/json", body);
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String body)
            throws java.io.IOException {
        respond(exchange, status, "application/json", body);
    }

    private static void respondXml(com.sun.net.httpserver.HttpExchange exchange, String body)
            throws java.io.IOException {
        respond(exchange, 200, "application/xml; charset=utf-8", body);
    }

    private static void respond(com.sun.net.httpserver.HttpExchange exchange, int status, String contentType,
            String body) throws java.io.IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) exchange.getResponseBody().write(bytes);
        exchange.close();
    }
}
