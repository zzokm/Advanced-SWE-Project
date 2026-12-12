package com.paylink.biller.catalog.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Exercises catalog API writes against the same PostgreSQL migrations used by the application. */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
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

    @Autowired private BillerAdministrationService administration;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void createsUpdatesDisablesAndAuditsBillerServicesAndInputFields() {
        BillerAdminView biller =
                administration.createBiller(
                        new CreateBillerRequest("AQUACO", "AquaCo", "SOAP_XML"),
                        "support-7",
                        "Onboard water services");
        ServiceAdminView service =
                administration.createService(
                        biller.id(),
                        new ServiceAdminRequest(
                                "Water bill",
                                "WATER",
                                new BigDecimal("5.00"),
                                new BigDecimal("5000.00"),
                                List.of(
                                        new ServiceAdminRequest.InputFieldRequest(
                                                "accountNumber",
                                                "Account number",
                                                "TEXT",
                                                true,
                                                "[0-9]{8}"))),
                        "support-7",
                        "Add water service");

        assertThat(jdbc.queryForObject(
                        "select count(*) from biller_input_fields where service_id = ? and field_name = 'accountNumber'",
                        Integer.class,
                        service.id()))
                .isEqualTo(1);

        ServiceAdminView updated =
                administration.updateService(
                        service.id(),
                        new ServiceAdminRequest(
                                "Water bill",
                                "WATER",
                                new BigDecimal("10.00"),
                                new BigDecimal("5000.00"),
                                List.of(
                                        new ServiceAdminRequest.InputFieldRequest(
                                                "accountNumber",
                                                "Account number",
                                                "TEXT",
                                                true,
                                                null))),
                        "support-7",
                        "Adjust service minimum");
        assertThat(updated.minimumAmount()).isEqualTo("10.00");

        administration.disableService(service.id(), "support-7", "Service retired");
        administration.disableBiller(biller.id(), "support-7", "Biller retired");

        assertThat(jdbc.queryForObject(
                        "select count(*) from audit_log where actor_id = 'support-7' and reason is not null",
                        Integer.class))
                .isEqualTo(5);
        assertThat(jdbc.queryForObject(
                        "select is_active from services where id = ?", Boolean.class, service.id()))
                .isFalse();
        assertThat(jdbc.queryForObject(
                        "select is_active from billers where id = ?", Boolean.class, biller.id()))
                .isFalse();
    }

    @Test
    void rejectsInvalidAmountRangesAndMissingAuditContext() {
        BillerAdminView biller =
                administration.createBiller(
                        new CreateBillerRequest("TESTCO", "TestCo", "REST_JSON"),
                        "support-7",
                        "Create for test");

        assertThatThrownBy(
                        () ->
                                administration.createService(
                                        biller.id(),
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
                                                                null))),
                                        "support-7",
                                        "Invalid range"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> administration.disableBiller(biller.id(), "", "No actor"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsDuplicateServiceInputFieldNames() {
        BillerAdminView biller =
                administration.createBiller(
                        new CreateBillerRequest("TESTCO", "TestCo", "REST_JSON"),
                        "support-7",
                        "Create for test");

        assertThatThrownBy(
                        () ->
                                administration.createService(
                                        biller.id(),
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
                                                                null))),
                                        "support-7",
                                        "Reject duplicate fields"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must be unique");
    }
}
