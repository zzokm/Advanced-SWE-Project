package com.paylink.support.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.accounts.persistence.CustomerEntity;
import com.paylink.accounts.persistence.CustomerRepository;
import com.paylink.support.port.PaymentDetail;
import com.paylink.support.port.PaymentSearchPort;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-20 and FR-21 endpoints: roles (ADR-005), statuses and error responses. */
@SpringBootTest
@AutoConfigureMockMvc
class SupportControllerTest {

    @Autowired MockMvc mvc;
    @Autowired CustomerRepository customers;
    @MockBean PaymentSearchPort payments;

    /** FR-21: the real adapter only accepts customers that exist. */
    private UUID knownCustomer() {
        return customers
                .save(new CustomerEntity("Support Web Test", UUID.randomUUID().toString(), null))
                .getId();
    }

    private static MockHttpServletRequestBuilder asSupport(MockHttpServletRequestBuilder request) {
        return request.header("X-Actor-Id", "support-7").header("X-Actor-Role", "SUPPORT");
    }

    private static MockHttpServletRequestBuilder asCustomer(MockHttpServletRequestBuilder request) {
        return request.header("X-Actor-Id", "customer-1").header("X-Actor-Role", "CUSTOMER");
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    @DisplayName("Without actor headers the payment search returns 401")
    void searchWithoutActor() throws Exception {
        mvc.perform(get("/api/v1/support/payments/PAY-1")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A customer cannot search payments or block accounts")
    void customerIsDenied() throws Exception {
        mvc.perform(asCustomer(get("/api/v1/support/payments/PAY-1"))).andExpect(status().isForbidden());
        mvc.perform(
                        asCustomer(
                                json(
                                        post("/api/v1/support/customers/{id}/block", UUID.randomUUID()),
                                        "{\"reason\":\"x\"}")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("An unknown reference returns 404 with a clear result")
    void unknownPaymentIs404() throws Exception {
        mvc.perform(asSupport(get("/api/v1/support/payments/PAY-NOPE")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("PAYMENT_NOT_FOUND"));
    }

    @Test
    @DisplayName("Support sees the payment with its history sections")
    void supportSeesHistory() throws Exception {
        UUID paymentId = UUID.randomUUID();
        when(payments.findByReference("PAY-OK"))
                .thenReturn(
                        Optional.of(
                                new PaymentDetail(
                                        paymentId,
                                        "PAY-OK",
                                        UUID.randomUUID(),
                                        UUID.randomUUID(),
                                        UUID.randomUUID(),
                                        "350.00",
                                        "2.50",
                                        "352.50",
                                        "COMPLETED",
                                        null,
                                        null,
                                        0,
                                        OffsetDateTime.parse("2026-12-14T10:00:00Z"),
                                        OffsetDateTime.parse("2026-12-14T10:00:05Z"))));

        mvc.perform(asSupport(get("/api/v1/support/payments/PAY-OK")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment.reference").value("PAY-OK"))
                .andExpect(jsonPath("$.payment.state").value("COMPLETED"))
                .andExpect(jsonPath("$.payment.totalAmount").value("352.50"))
                .andExpect(jsonPath("$.ledger").isArray())
                .andExpect(jsonPath("$.notifications").isArray())
                .andExpect(jsonPath("$.reconciliation").isArray())
                .andExpect(jsonPath("$.audit").isArray());
    }

    @Test
    @DisplayName("A block without a reason returns 400 and the account stays active")
    void blockWithoutReasonIs400() throws Exception {
        UUID customerId = knownCustomer();

        mvc.perform(asSupport(post("/api/v1/support/customers/{id}/block", customerId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_REQUEST"));
        mvc.perform(asSupport(post("/api/v1/support/customers/{id}/unblock", customerId)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Block, repeat block, unblock and repeat unblock give 200, 409, 200 and 409")
    void blockAndUnblockSequence() throws Exception {
        UUID customerId = knownCustomer();
        String reason = "{\"reason\":\"suspicious activity\"}";

        mvc.perform(asSupport(json(post("/api/v1/support/customers/{id}/block", customerId), reason)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BLOCKED"));
        mvc.perform(asSupport(json(post("/api/v1/support/customers/{id}/block", customerId), reason)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ACCOUNT_STATUS_UNCHANGED"));
        mvc.perform(asSupport(post("/api/v1/support/customers/{id}/unblock", customerId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        mvc.perform(asSupport(post("/api/v1/support/customers/{id}/unblock", customerId)))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("Blocking an unknown customer returns 404, not 500")
    void unknownCustomerBlockIs404() throws Exception {
        mvc.perform(
                        asSupport(
                                json(
                                        post(
                                                "/api/v1/support/customers/{id}/block",
                                                UUID.randomUUID()),
                                        "{\"reason\":\"fraud\"}")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("CUSTOMER_NOT_FOUND"));
    }
}
