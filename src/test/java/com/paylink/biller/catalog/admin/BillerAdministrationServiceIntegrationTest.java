package com.paylink.biller.catalog.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Exercises the catalog admin API against the same PostgreSQL migrations used by the application. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class BillerAdministrationServiceIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        properties.add("spring.datasource.username", POSTGRES::getUsername);
        properties.add("spring.datasource.password", POSTGRES::getPassword);
        properties.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        properties.add("spring.flyway.enabled", () -> true);
        properties.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        properties.add(
                "spring.jpa.properties.hibernate.dialect",
                () -> "org.hibernate.dialect.PostgreSQLDialect");
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void createsUpdatesDisablesAndAuditsBillerServicesAndInputFields() throws Exception {
        var billerResponse =
                mvc.perform(
                                post("/api/v1/admin/billers")
                                        .header("X-Admin-Id", "support-7")
                                        .header("X-Reason", "Onboard water services")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                objectMapper.writeValueAsString(
                                                        new CreateBillerRequest(
                                                                "AQUACO", "AquaCo", "SOAP_XML"))))
                        .andExpect(status().isCreated())
                        .andReturn();
        BillerAdminView biller =
                objectMapper.readValue(
                        billerResponse.getResponse().getContentAsString(), BillerAdminView.class);
        mvc.perform(
                        put("/api/v1/admin/billers/{billerId}", biller.id())
                                .header("X-Admin-Id", "support-7")
                                .header("X-Reason", "Rename biller")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        objectMapper.writeValueAsString(
                                                new UpdateBillerRequest(
                                                        "AquaCo Consumer", "SOAP_XML"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("AquaCo Consumer"));

        ServiceAdminRequest serviceRequest =
                new ServiceAdminRequest(
                        "Water bill",
                        "WATER",
                        new BigDecimal("5.00"),
                        new BigDecimal("5000.00"),
                        List.of(
                                new ServiceAdminRequest.InputFieldRequest(
                                        "accountNumber", "Account number", "TEXT", true, "[0-9]{8}")));
        var serviceResponse =
                mvc.perform(
                                post("/api/v1/admin/billers/{billerId}/services", biller.id())
                                        .header("X-Admin-Id", "support-7")
                                        .header("X-Reason", "Add water service")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(serviceRequest)))
                        .andExpect(status().isCreated())
                        .andReturn();
        ServiceAdminView service =
                objectMapper.readValue(
                        serviceResponse.getResponse().getContentAsString(), ServiceAdminView.class);

        assertThat(jdbc.queryForObject(
                        "select count(*) from biller_input_fields where service_id = ? and field_name = 'accountNumber'",
                        Integer.class,
                        service.id()))
                .isEqualTo(1);

        ServiceAdminRequest updatedRequest =
                new ServiceAdminRequest(
                        "Water bill",
                        "WATER",
                        new BigDecimal("10.00"),
                        new BigDecimal("5000.00"),
                        List.of(
                                new ServiceAdminRequest.InputFieldRequest(
                                        "accountNumber", "Account number", "TEXT", true, null)));
        var updatedResponse =
                mvc.perform(
                                put("/api/v1/admin/services/{serviceId}", service.id())
                                        .header("X-Admin-Id", "support-7")
                                        .header("X-Reason", "Adjust service minimum")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(updatedRequest)))
                        .andExpect(status().isOk())
                        .andReturn();
        ServiceAdminView updated =
                objectMapper.readValue(
                        updatedResponse.getResponse().getContentAsString(), ServiceAdminView.class);
        assertThat(updated.minimumAmount()).isEqualTo("10.00");

        mvc.perform(
                        delete("/api/v1/admin/services/{serviceId}", service.id())
                                .header("X-Admin-Id", "support-7")
                                .header("X-Reason", "Service retired"))
                .andExpect(status().isNoContent());
        mvc.perform(
                        delete("/api/v1/admin/billers/{billerId}", biller.id())
                                .header("X-Admin-Id", "support-7")
                                .header("X-Reason", "Biller retired"))
                .andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject(
                        "select count(*) from audit_log where actor_id = 'support-7' and reason is not null",
                        Integer.class))
                .isEqualTo(6);
        assertThat(jdbc.queryForObject(
                        "select is_active from services where id = ?", Boolean.class, service.id()))
                .isFalse();
        assertThat(jdbc.queryForObject(
                        "select is_active from billers where id = ?", Boolean.class, biller.id()))
                .isFalse();
    }

    @Test
    void rejectsInvalidAmountRangesAndMissingAuditContext() throws Exception {
        var billerResponse =
                mvc.perform(
                                post("/api/v1/admin/billers")
                                        .header("X-Admin-Id", "support-7")
                                        .header("X-Reason", "Create for test")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                objectMapper.writeValueAsString(
                                                        new CreateBillerRequest(
                                                                "TESTCO", "TestCo", "REST_JSON"))))
                        .andExpect(status().isCreated())
                        .andReturn();
        BillerAdminView biller =
                objectMapper.readValue(
                        billerResponse.getResponse().getContentAsString(), BillerAdminView.class);

        mvc.perform(
                        post("/api/v1/admin/billers/{billerId}/services", biller.id())
                                .header("X-Admin-Id", "support-7")
                                .header("X-Reason", "Invalid range")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        objectMapper.writeValueAsString(
                                                new ServiceAdminRequest(
                                                        "Invalid",
                                                        "TEST",
                                                        new BigDecimal("20.00"),
                                                        new BigDecimal("10.00"),
                                                        List.of(
                                                                new ServiceAdminRequest.InputFieldRequest(
                                                                        "account",
                                                                        "Account",
                                                                        "TEXT",
                                                                        true,
                                                                        null))))))
                .andExpect(status().isBadRequest());

        mvc.perform(
                        post("/api/v1/admin/billers/{billerId}/services", biller.id())
                                .header("X-Admin-Id", "support-7")
                                .header("X-Reason", "Invalid field validator")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        objectMapper.writeValueAsString(
                                                new ServiceAdminRequest(
                                                        "Invalid validator",
                                                        "TEST",
                                                        new BigDecimal("5.00"),
                                                        new BigDecimal("20.00"),
                                                        List.of(
                                                                new ServiceAdminRequest.InputFieldRequest(
                                                                        "account",
                                                                        "Account",
                                                                        "TEXT",
                                                                        true,
                                                                        "[0-9"))))))
                .andExpect(status().isBadRequest());

        mvc.perform(
                        delete("/api/v1/admin/billers/{billerId}", biller.id())
                                .header("X-Reason", "No actor"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsDuplicateServiceInputFieldNames() throws Exception {
        var billerResponse =
                mvc.perform(
                                post("/api/v1/admin/billers")
                                        .header("X-Admin-Id", "support-7")
                                        .header("X-Reason", "Create for test")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                objectMapper.writeValueAsString(
                                                        new CreateBillerRequest(
                                                                "TESTCO", "TestCo", "REST_JSON"))))
                        .andExpect(status().isCreated())
                        .andReturn();
        BillerAdminView biller =
                objectMapper.readValue(
                        billerResponse.getResponse().getContentAsString(), BillerAdminView.class);

        mvc.perform(
                        post("/api/v1/admin/billers/{billerId}/services", biller.id())
                                .header("X-Admin-Id", "support-7")
                                .header("X-Reason", "Reject duplicate fields")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        objectMapper.writeValueAsString(
                                                new ServiceAdminRequest(
                                                        "Duplicate fields",
                                                        "TEST",
                                                        new BigDecimal("5.00"),
                                                        new BigDecimal("20.00"),
                                                        List.of(
                                                                new ServiceAdminRequest.InputFieldRequest(
                                                                        "account",
                                                                        "Account",
                                                                        "TEXT",
                                                                        true,
                                                                        null),
                                                                new ServiceAdminRequest.InputFieldRequest(
                                                                        "account",
                                                                        "Other account",
                                                                        "TEXT",
                                                                        false,
                                                                        null))))))
                .andExpect(status().isBadRequest());
    }
}
