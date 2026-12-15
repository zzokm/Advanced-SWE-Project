package com.paylink.reconciliation.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.reconciliation.config.ReconciliationProperties;
import com.paylink.reconciliation.port.SettlementFetchException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The nightly pull reads GET /api/settlements/{date} from a biller (settlement-file-contract.md). */
class HttpSettlementSourceTest {

    private static final String CSV =
            "payment_reference,biller_reference,amount,paid_at\n"
                    + "PAY-1,ELEC-PAY-1,350.00,2026-12-12T14:03:11+02:00\n";

    private HttpServer server;

    @BeforeEach
    void startBiller() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/settlements/2026-12-12", exchange -> respond(exchange, 200, CSV));
        server.createContext("/api/settlements/2026-12-13", exchange -> respond(exchange, 500, "boom"));
        server.start();
    }

    @AfterEach
    void stopBiller() {
        server.stop(0);
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "text/csv; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private HttpSettlementSource sourceFor(String billerCode, URI baseUrl) {
        return new HttpSettlementSource(
                new ReconciliationProperties(
                        List.of(new ReconciliationProperties.Source(billerCode, baseUrl))));
    }

    private URI runningBiller() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/");
    }

    @Test
    @DisplayName("The file of a day is fetched as text")
    void fetchesTheFile() {
        HttpSettlementSource source = sourceFor("ELECTROCO", runningBiller());

        assertThat(source.fetch("ELECTROCO", LocalDate.parse("2026-12-12"))).isEqualTo(CSV);
    }

    @Test
    @DisplayName("A server error is reported as a fetch failure")
    void serverErrorFails() {
        HttpSettlementSource source = sourceFor("ELECTROCO", runningBiller());

        assertThatThrownBy(() -> source.fetch("ELECTROCO", LocalDate.parse("2026-12-13")))
                .isInstanceOf(SettlementFetchException.class);
    }

    @Test
    @DisplayName("A biller that is not reachable is reported as a fetch failure")
    void unreachableBillerFails() {
        HttpSettlementSource source = sourceFor("ELECTROCO", URI.create("http://127.0.0.1:1"));

        assertThatThrownBy(() -> source.fetch("ELECTROCO", LocalDate.parse("2026-12-12")))
                .isInstanceOf(SettlementFetchException.class);
    }

    @Test
    @DisplayName("A biller without a configured source is reported as a fetch failure")
    void unconfiguredBillerFails() {
        HttpSettlementSource source = sourceFor("ELECTROCO", runningBiller());

        assertThatThrownBy(() -> source.fetch("AQUACO", LocalDate.parse("2026-12-12")))
                .isInstanceOf(SettlementFetchException.class)
                .hasMessageContaining("AQUACO");
    }
}
