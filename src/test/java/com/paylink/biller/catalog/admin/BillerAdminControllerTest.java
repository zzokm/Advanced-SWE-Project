package com.paylink.biller.catalog.admin;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BillerAdminController.class)
@Import(BillerAdminExceptionHandler.class)
class BillerAdminControllerTest {

    @Autowired private MockMvc mvc;
    @MockBean private BillerAdministrationService administration;

    @Test
    void createsBillerAndCarriesAdminAuditContext() throws Exception {
        UUID id = UUID.randomUUID();
        when(administration.createBiller(any(), eq("admin-1"), eq("New partner")))
                .thenReturn(new BillerAdminView(id, "AQUACO", "AquaCo", "SOAP_XML", true));

        mvc.perform(post("/api/v1/admin/billers")
                        .header("X-Actor-Id", "admin-1")
                        .header("X-Actor-Role", "ADMIN")
                        .header("X-Admin-Id", "admin-1")
                        .header("X-Reason", "New partner")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"AQUACO","name":"AquaCo","protocol":"SOAP_XML"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.code").value("AQUACO"));

        verify(administration).createBiller(any(), eq("admin-1"), eq("New partner"));
    }

    @Test
    void enablesBillerAndServiceWithAuditContext() throws Exception {
        UUID billerId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        when(administration.enableBiller(eq(billerId), eq("admin-1"), eq("Restore partner")))
                .thenReturn(new BillerAdminView(billerId, "AQUACO", "AquaCo", "SOAP_XML", true));
        when(administration.enableService(eq(serviceId), eq("admin-1"), eq("Restore service")))
                .thenReturn(
                        new ServiceAdminView(
                                serviceId, billerId, "Water bill", "WATER", "5.00", "500.00", true));

        mvc.perform(post("/api/v1/admin/billers/{billerId}/enable", billerId)
                        .header("X-Actor-Id", "admin-1")
                        .header("X-Actor-Role", "ADMIN")
                        .header("X-Reason", "Restore partner"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(billerId.toString()))
                .andExpect(jsonPath("$.active").value(true));

        mvc.perform(post("/api/v1/admin/services/{serviceId}/enable", serviceId)
                        .header("X-Actor-Id", "admin-1")
                        .header("X-Actor-Role", "ADMIN")
                        .header("X-Reason", "Restore service"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(serviceId.toString()))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void rejectsMalformedBillerRequest() throws Exception {
        mvc.perform(post("/api/v1/admin/billers")
                        .header("X-Actor-Id", "admin-1")
                        .header("X-Actor-Role", "ADMIN")
                        .header("X-Reason", "New partner")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"bad code!","name":"","protocol":"REST_JSON"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void enablesBillerAndServiceAndCarriesAdminAuditContext() throws Exception {
        UUID billerId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        when(administration.enableBiller(billerId, "admin-1", "Re-enable partner"))
                .thenReturn(new BillerAdminView(billerId, "AQUACO", "AquaCo", "SOAP_XML", true));
        when(administration.enableService(serviceId, "admin-1", "Re-enable service"))
                .thenReturn(
                        new ServiceAdminView(
                                serviceId, billerId, "Water bill", "WATER", "5.00", "5000.00", true));

        mvc.perform(post("/api/v1/admin/billers/{billerId}/enable", billerId)
                        .header("X-Actor-Id", "admin-1")
                        .header("X-Actor-Role", "ADMIN")
                        .header("X-Reason", "Re-enable partner"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(billerId.toString()))
                .andExpect(jsonPath("$.active").value(true));

        mvc.perform(post("/api/v1/admin/services/{serviceId}/enable", serviceId)
                        .header("X-Actor-Id", "admin-1")
                        .header("X-Actor-Role", "ADMIN")
                        .header("X-Reason", "Re-enable service"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(serviceId.toString()))
                .andExpect(jsonPath("$.active").value(true));

        verify(administration).enableBiller(billerId, "admin-1", "Re-enable partner");
        verify(administration).enableService(serviceId, "admin-1", "Re-enable service");
    }

    @Test
    void missingActorHeadersReturns401() throws Exception {
        mvc.perform(post("/api/v1/admin/billers")
                        .header("X-Admin-Id", "spoofed-admin")
                        .header("X-Reason", "Unauthorized attempt")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"AQUACO","name":"AquaCo","protocol":"SOAP_XML"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonAdminRoleReturns403() throws Exception {
        mvc.perform(post("/api/v1/admin/billers")
                        .header("X-Actor-Id", "support-1")
                        .header("X-Actor-Role", "SUPPORT")
                        .header("X-Reason", "Not admin")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"AQUACO","name":"AquaCo","protocol":"SOAP_XML"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void conflictingAdminIdAndActorIdReturns400() throws Exception {
        mvc.perform(post("/api/v1/admin/billers")
                        .header("X-Actor-Id", "admin-1")
                        .header("X-Actor-Role", "ADMIN")
                        .header("X-Admin-Id", "spoofed-admin")
                        .header("X-Reason", "Conflicting identity")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code":"AQUACO","name":"AquaCo","protocol":"SOAP_XML"}
                                """))
                .andExpect(status().isBadRequest());
    }
}
