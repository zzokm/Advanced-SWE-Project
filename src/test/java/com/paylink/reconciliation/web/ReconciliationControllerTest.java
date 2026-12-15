package com.paylink.reconciliation.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.paylink.common.events.EventPublisher;
import com.paylink.reconciliation.domain.SettlementSource;
import com.paylink.reconciliation.service.ReconciliationService;
import com.paylink.reconciliation.service.SettlementImportResult;
import com.paylink.reconciliation.service.SettlementImportService;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

/** FR-26 endpoints: roles (ADR-005), import, rejection and report lookup. */
@SpringBootTest
@AutoConfigureMockMvc
class ReconciliationControllerTest {

    private static final String FILE =
            "payment_reference,biller_reference,amount,paid_at\n"
                    + "PAY-1,ELEC-PAY-1,350.00,2026-12-12T14:03:11+02:00\n"
                    + "PAY-2,ELEC-PAY-2,10.50,2026-12-12T15:40:02+02:00\n";
    private static final String DAY = "2026-12-12";

    @Autowired MockMvc mvc;
    @Autowired SettlementImportService importer;
    @Autowired ReconciliationService reconciliation;
    @MockBean EventPublisher events;

    private static String newBiller() {
        return "B-" + UUID.randomUUID();
    }

    private static MockMultipartHttpServletRequestBuilder upload(String biller, String content) {
        return multipart("/api/v1/reconciliation/settlements/{biller}/{date}", biller, DAY)
                .file(
                        new MockMultipartFile(
                                "file", "settlement.csv", "text/csv", content.getBytes(StandardCharsets.UTF_8)));
    }

    private static MockMultipartHttpServletRequestBuilder asSupport(
            MockMultipartHttpServletRequestBuilder request) {
        return (MockMultipartHttpServletRequestBuilder)
                request.header("X-Actor-Id", "support-7").header("X-Actor-Role", "SUPPORT");
    }

    private static MockHttpServletRequestBuilder asSupport(MockHttpServletRequestBuilder request) {
        return request.header("X-Actor-Id", "support-7").header("X-Actor-Role", "SUPPORT");
    }

    @Test
    @DisplayName("Without actor headers the import returns 401")
    void importWithoutActorIs401() throws Exception {
        mvc.perform(upload(newBiller(), FILE)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A customer cannot import or read reports")
    void customerIs403() throws Exception {
        mvc.perform(
                        upload(newBiller(), FILE)
                                .header("X-Actor-Id", "customer-1")
                                .header("X-Actor-Role", "CUSTOMER"))
                .andExpect(status().isForbidden());
        mvc.perform(
                        get("/api/v1/reconciliation/reports")
                                .header("X-Actor-Id", "customer-1")
                                .header("X-Actor-Role", "CUSTOMER"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Support imports a valid file: 202, stored as Received, event published")
    void supportImportsValidFile() throws Exception {
        mvc.perform(asSupport(upload(newBiller(), FILE)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.settlementId").exists())
                .andExpect(jsonPath("$.rowCount").value(2))
                .andExpect(jsonPath("$.status").value("RECEIVED"))
                .andExpect(jsonPath("$.reportId").doesNotExist());

        verify(events).publish(any());
    }

    @Test
    @DisplayName("A malformed file returns 400 with a clear reason")
    void malformedFileIs400() throws Exception {
        mvc.perform(asSupport(upload(newBiller(), "payment_reference,biller_reference,amount,paid_at\n")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_SETTLEMENT_FILE"))
                .andExpect(jsonPath("$.message").value("The settlement file has no payment rows"));
    }

    @Test
    @DisplayName("A biller code longer than the column returns 400, not a database error")
    void tooLongBillerCodeIs400() throws Exception {
        mvc.perform(asSupport(upload("B".repeat(60), FILE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_SETTLEMENT_FILE"));
    }

    @Test
    @DisplayName("Importing the same biller and day again returns the same settlement")
    void sameDayTwiceReturnsTheSameSettlement() throws Exception {
        String biller = newBiller();

        String first =
                mvc.perform(asSupport(upload(biller, FILE)))
                        .andExpect(status().isAccepted())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        String second =
                mvc.perform(asSupport(upload(biller, FILE)))
                        .andExpect(status().isAccepted())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        assertThat((String) JsonPath.read(second, "$.settlementId"))
                .isEqualTo(JsonPath.read(first, "$.settlementId"));
    }

    @Test
    @DisplayName("Reports are found by biller and date and shown with their differences")
    void reportsAreFoundAndRead() throws Exception {
        String biller = newBiller();
        SettlementImportResult imported =
                importer.importFile(biller, java.time.LocalDate.parse(DAY), FILE, SettlementSource.PULL);
        UUID reportId = reconciliation.reconcile(imported.settlementId()).getId();

        mvc.perform(
                        asSupport(
                                get("/api/v1/reconciliation/reports")
                                        .param("billerCode", biller)
                                        .param("date", DAY)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].reportId").value(reportId.toString()))
                .andExpect(jsonPath("$[0].differenceCount").value(2));

        mvc.perform(asSupport(get("/api/v1/reconciliation/reports/{id}", reportId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.billerCode").value(biller))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].outcome").value("UNKNOWN_TO_PAYLINK"))
                .andExpect(jsonPath("$.items[0].listedAmount").isString());
    }

    @Test
    @DisplayName("An unknown report returns 404")
    void unknownReportIs404() throws Exception {
        mvc.perform(asSupport(get("/api/v1/reconciliation/reports/{id}", UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));
    }
}
