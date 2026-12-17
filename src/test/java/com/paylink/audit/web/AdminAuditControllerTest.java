package com.paylink.audit.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-25: Admin audit search endpoint. */
@SpringBootTest
@AutoConfigureMockMvc
class AdminAuditControllerTest {

    private static final String AUDIT = "/api/v1/admin/audit";

    @Autowired MockMvc mvc;
    @Autowired AuditPort audit;

    private static MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder request) {
        return request.header("X-Actor-Id", "admin-1").header("X-Actor-Role", "ADMIN");
    }

    @Test
    @DisplayName("Missing actor headers return 401")
    void missingHeadersAre401() throws Exception {
        mvc.perform(get(AUDIT)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Support role cannot search the audit log")
    void supportIs403() throws Exception {
        mvc.perform(
                        get(AUDIT)
                                .header("X-Actor-Id", "support-7")
                                .header("X-Actor-Role", "SUPPORT"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Admin can filter audit records by entityId")
    void adminSearchesByEntityId() throws Exception {
        UUID entityId = UUID.randomUUID();
        audit.record(
                new AuditEntry(
                        "ADMIN",
                        "admin-test",
                        "CONFIG_CHANGED",
                        "RUNTIME_CONFIG",
                        entityId,
                        "Updated limit",
                        null));

        mvc.perform(asAdmin(get(AUDIT).param("entityId", entityId.toString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].entityId").value(entityId.toString()))
                .andExpect(jsonPath("$[0].actorId").value("admin-test"))
                .andExpect(jsonPath("$[0].action").value("CONFIG_CHANGED"));
    }

    @Test
    @DisplayName("Inverted date range returns 400")
    void invertedRangeIs400() throws Exception {
        mvc.perform(
                        asAdmin(
                                get(AUDIT)
                                        .param("from", "2026-12-12T00:00:00Z")
                                        .param("to", "2026-12-10T00:00:00Z")))
                .andExpect(status().isBadRequest());
    }
}
