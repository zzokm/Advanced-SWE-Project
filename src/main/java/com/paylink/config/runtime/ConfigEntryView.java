package com.paylink.config.runtime;

import java.time.Instant;

/** A setting that currently has a runtime value. */
public record ConfigEntryView(String key, String value, String updatedBy, Instant updatedAt) {

    static ConfigEntryView of(RuntimeConfigEntity entity) {
        return new ConfigEntryView(
                entity.getConfigKey(),
                entity.getConfigValue(),
                entity.getUpdatedBy(),
                entity.getUpdatedAt());
    }
}
