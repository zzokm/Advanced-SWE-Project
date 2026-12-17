package com.paylink.config.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.paylink.config.runtime.RuntimeConfigRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** FR-24 endpoints: admin only (ADR-005), validation and reset. */
@SpringBootTest
@AutoConfigureMockMvc
class AdminConfigControllerTest {

    private static final String CONFIG = "/api/v1/admin/config";

    @Autowired MockMvc mvc;
    @Autowired RuntimeConfigRepository repository;

    @AfterEach
    void cleanUp() {
        repository.deleteAll();
    }

    private static MockHttpServletRequestBuilder asAdmin(MockHttpServletRequestBuilder request) {
        return request.header("X-Actor-Id", "admin-1").header("X-Actor-Role", "ADMIN");
    }

    private static MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request, String json) {
        return request.contentType(MediaType.APPLICATION_JSON).content(json);
    }

    @Test
    @DisplayName("Without actor headers the configuration cannot be read")
    void withoutActorIs401() throws Exception {
        mvc.perform(get(CONFIG)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Support cannot change the configuration, only an admin can")
    void supportIs403() throws Exception {
        mvc.perform(
                        body(put(CONFIG + "/fees.electricity"), "{\"value\":\"3.00\",\"reason\":\"x\"}")
                                .header("X-Actor-Id", "support-7")
                                .header("X-Actor-Role", "SUPPORT"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("An admin changes a fee and sees it in the list")
    void adminChangesAFee() throws Exception {
        mvc.perform(
                        asAdmin(
                                body(
                                        put(CONFIG + "/fees.electricity"),
                                        "{\"value\":\"3\",\"reason\":\"price review\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.key").value("fees.electricity"))
                .andExpect(jsonPath("$.value").value("3.00"))
                .andExpect(jsonPath("$.updatedBy").value("admin-1"));

        mvc.perform(asAdmin(get(CONFIG)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overrides.length()").value(1))
                .andExpect(jsonPath("$.overrides[0].key").value("fees.electricity"))
                .andExpect(jsonPath("$.editableKeys").isNotEmpty());
    }

    @Test
    @DisplayName("A value that does not fit the setting returns 400")
    void invalidValueIs400() throws Exception {
        mvc.perform(
                        asAdmin(
                                body(
                                        put(CONFIG + "/fees.electricity"),
                                        "{\"value\":\"-1\",\"reason\":\"oops\"}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_CONFIG"));
        mvc.perform(
                        asAdmin(
                                body(
                                        put(CONFIG + "/spring.datasource.password"),
                                        "{\"value\":\"x\",\"reason\":\"oops\"}")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("A change without a reason returns 400")
    void missingReasonIs400() throws Exception {
        mvc.perform(asAdmin(body(put(CONFIG + "/fees.water"), "{\"value\":\"3.00\"}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_CONFIG"));
    }

    @Test
    @DisplayName("A reset returns 204, and resetting again returns 404")
    void resetThenResetAgain() throws Exception {
        mvc.perform(
                        asAdmin(
                                body(
                                        put(CONFIG + "/fees.water"),
                                        "{\"value\":\"3.00\",\"reason\":\"change\"}")))
                .andExpect(status().isOk());

        mvc.perform(asAdmin(delete(CONFIG + "/fees.water").param("reason", "back to default")))
                .andExpect(status().isNoContent());
        mvc.perform(asAdmin(delete(CONFIG + "/fees.water").param("reason", "again")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_OVERRIDDEN"));
    }
}
