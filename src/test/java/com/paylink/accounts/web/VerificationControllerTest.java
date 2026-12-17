package com.paylink.accounts.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.accounts.service.AlreadyVerifiedException;
import com.paylink.accounts.service.CustomerNotFoundException;
import com.paylink.accounts.service.VerificationService;
import com.paylink.accounts.service.VerificationView;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(VerificationController.class)
class VerificationControllerTest {

    @Autowired MockMvc mvc;
    @MockBean VerificationService verification;

    private final UUID customerId = UUID.randomUUID();
    private final UUID requestId = UUID.randomUUID();

    @Test
    void submitReturns201AndPending() throws Exception {
        when(verification.submit(eq(customerId), any()))
                .thenReturn(new VerificationView(requestId, customerId, "PENDING"));

        mvc.perform(
                        post("/api/v1/customers/{id}/verification-requests", customerId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"documentRef\":\"national-id-photo\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.requestId").value(requestId.toString()));
    }

    @Test
    void submitForUnknownCustomerReturns404() throws Exception {
        when(verification.submit(eq(customerId), any()))
                .thenThrow(new CustomerNotFoundException(customerId));

        mvc.perform(
                        post("/api/v1/customers/{id}/verification-requests", customerId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"documentRef\":\"doc\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void submitWhenAlreadyVerifiedReturns409() throws Exception {
        when(verification.submit(eq(customerId), any())).thenThrow(new AlreadyVerifiedException());

        mvc.perform(
                        post("/api/v1/customers/{id}/verification-requests", customerId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"documentRef\":\"doc\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void approveWithAdminHeadersReturnsApproved() throws Exception {
        when(verification.approve(requestId, "admin-1"))
                .thenReturn(new VerificationView(requestId, customerId, "APPROVED"));

        mvc.perform(
                        post("/api/v1/admin/verification-requests/{id}/approve", requestId)
                                .header("X-Actor-Id", "admin-1")
                                .header("X-Actor-Role", "ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void approveWithMatchingLegacyAdminHeaderSucceeds() throws Exception {
        when(verification.approve(requestId, "admin-1"))
                .thenReturn(new VerificationView(requestId, customerId, "APPROVED"));

        mvc.perform(
                        post("/api/v1/admin/verification-requests/{id}/approve", requestId)
                                .header("X-Actor-Id", "admin-1")
                                .header("X-Actor-Role", "ADMIN")
                                .header("X-Admin-Id", "admin-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void approveWithoutActorHeadersReturns401() throws Exception {
        mvc.perform(post("/api/v1/admin/verification-requests/{id}/approve", requestId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectWithoutActorHeadersReturns401() throws Exception {
        mvc.perform(
                        post("/api/v1/admin/verification-requests/{id}/reject", requestId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"reason\":\"Blurry photo\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void approveWithNonAdminRoleReturns403() throws Exception {
        mvc.perform(
                        post("/api/v1/admin/verification-requests/{id}/approve", requestId)
                                .header("X-Actor-Id", "support-7")
                                .header("X-Actor-Role", "SUPPORT"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectWithNonAdminRoleReturns403() throws Exception {
        mvc.perform(
                        post("/api/v1/admin/verification-requests/{id}/reject", requestId)
                                .header("X-Actor-Id", "cust-1")
                                .header("X-Actor-Role", "CUSTOMER")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"reason\":\"Blurry photo\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void approveWithConflictingIdentitiesReturns400() throws Exception {
        mvc.perform(
                        post("/api/v1/admin/verification-requests/{id}/approve", requestId)
                                .header("X-Actor-Id", "admin-1")
                                .header("X-Actor-Role", "ADMIN")
                                .header("X-Admin-Id", "spoofed-admin"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectWithConflictingIdentitiesReturns400() throws Exception {
        mvc.perform(
                        post("/api/v1/admin/verification-requests/{id}/reject", requestId)
                                .header("X-Actor-Id", "admin-1")
                                .header("X-Actor-Role", "ADMIN")
                                .header("X-Admin-Id", "spoofed-admin")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"reason\":\"Blurry photo\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectNeedsAReason() throws Exception {
        mvc.perform(
                        post("/api/v1/admin/verification-requests/{id}/reject", requestId)
                                .header("X-Actor-Id", "admin-1")
                                .header("X-Actor-Role", "ADMIN")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
