package com.paylink.config.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.paylink.audit.persistence.AuditLogEntity;
import com.paylink.audit.persistence.AuditLogRepository;
import com.paylink.config.Actor;
import com.paylink.config.ActorContext;
import com.paylink.config.Role;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** FR-24: a change applies to the next read, is audited, and can be reset. */
@SpringBootTest
class RuntimeConfigServiceTest {

    @Autowired RuntimeConfigService config;
    @Autowired RuntimeConfigRepository repository;
    @Autowired AuditLogRepository auditRows;

    @BeforeEach
    void actAsAdmin() {
        repository.deleteAll();
        ActorContext.set(new Actor("admin-1", Role.ADMIN));
    }

    @AfterEach
    void cleanUp() {
        ActorContext.clear();
        repository.deleteAll();
    }

    private List<AuditLogEntity> auditOf(String key) {
        UUID id = repository.findByConfigKey(key).orElseThrow().getId();
        return auditRows.findByEntityId(id).stream()
                .sorted(Comparator.comparing(AuditLogEntity::getCreatedAt))
                .toList();
    }

    @Test
    @DisplayName("A change is stored and the next read uses it at once")
    void changeAppliesImmediately() {
        BigDecimal fromFile = new BigDecimal("2.50");
        assertThat(config.decimalOr("fees.electricity", fromFile)).isEqualByComparingTo("2.50");

        config.update("fees.electricity", "3", "risk request");

        assertThat(config.get("fees.electricity")).contains("3.00");
        assertThat(config.decimalOr("fees.electricity", fromFile)).isEqualByComparingTo("3.00");
    }

    @Test
    @DisplayName("Without a runtime value the value from the configuration files is used")
    void fallbackWhenNothingIsSet() {
        assertThat(config.get("limits.basic-daily")).isEmpty();
        assertThat(config.decimalOr("limits.basic-daily", new BigDecimal("5000.00")))
                .isEqualByComparingTo("5000.00");
        assertThat(config.intOr("fraud.velocity.max-payments", 5)).isEqualTo(5);
    }

    @Test
    @DisplayName("Each change is audited with the actor, the reason and the old and new value")
    void changesAreAudited() {
        config.update("fees.electricity", "3.00", "first change");
        config.update("fees.electricity", "3.50", "second change");

        List<AuditLogEntity> rows = auditOf("fees.electricity");
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).getMetadata()).contains("\"old\":null", "\"new\":\"3.00\"");
        assertThat(rows.get(1).getMetadata()).contains("\"old\":\"3.00\"", "\"new\":\"3.50\"");
        assertThat(rows.get(1).getAction()).isEqualTo("CONFIG_UPDATED");
        assertThat(rows.get(1).getActorId()).isEqualTo("admin-1");
        assertThat(rows.get(1).getActorType()).isEqualTo("ADMIN");
        assertThat(rows.get(1).getReason()).isEqualTo("second change");
    }

    @Test
    @DisplayName("An invalid value is rejected and nothing is stored or audited")
    void invalidValueStoresNothing() {
        assertThatThrownBy(() -> config.update("fees.electricity", "-5", "oops"))
                .isInstanceOf(InvalidConfigException.class);

        assertThat(config.get("fees.electricity")).isEmpty();
        assertThat(auditRows.findAll()).noneMatch(row -> row.getAction().equals("CONFIG_UPDATED")
                && row.getReason() != null && row.getReason().equals("oops"));
    }

    @Test
    @DisplayName("A change without a reason is rejected")
    void reasonIsRequired() {
        assertThatThrownBy(() -> config.update("fees.water", "3.00", " "))
                .isInstanceOf(InvalidConfigException.class);

        assertThat(config.get("fees.water")).isEmpty();
    }

    @Test
    @DisplayName("A reset removes the runtime value and is audited")
    void resetRestoresTheFileValue() {
        config.update("fees.water", "3.00", "change");
        UUID id = repository.findByConfigKey("fees.water").orElseThrow().getId();

        config.reset("fees.water", "back to default");

        assertThat(config.get("fees.water")).isEmpty();
        List<AuditLogEntity> rows = auditRows.findByEntityId(id);
        assertThat(rows).extracting(AuditLogEntity::getAction)
                .containsExactlyInAnyOrder("CONFIG_UPDATED", "CONFIG_RESET");
    }

    @Test
    @DisplayName("Resetting a setting that has no runtime value is reported")
    void resetWithoutOverride() {
        assertThatThrownBy(() -> config.reset("fees.water", "nothing to reset"))
                .isInstanceOf(ConfigOverrideNotFoundException.class);
    }
}
