package com.paylink.config.runtime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A setting changed at runtime. */
@Entity
@Table(name = "runtime_config")
public class RuntimeConfigEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false)
    private UUID id;

    @Column(name = "config_key", nullable = false, unique = true, length = 100, updatable = false)
    private String configKey;

    @Column(name = "config_value", nullable = false, length = 255)
    private String configValue;

    @Column(name = "updated_by", nullable = false, length = 100)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected RuntimeConfigEntity() {}

    public RuntimeConfigEntity(String configKey, String configValue, String updatedBy) {
        this.configKey = configKey;
        this.configValue = configValue;
        this.updatedBy = updatedBy;
        this.updatedAt = Instant.now();
    }

    public void change(String newValue, String newUpdatedBy) {
        this.configValue = newValue;
        this.updatedBy = newUpdatedBy;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getConfigKey() {
        return configKey;
    }

    public String getConfigValue() {
        return configValue;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
