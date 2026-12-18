package com.paylink.config.runtime;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** JPA repository for persisted runtime configuration overrides (FR-24). */
public interface RuntimeConfigRepository extends JpaRepository<RuntimeConfigEntity, UUID> {

    Optional<RuntimeConfigEntity> findByConfigKey(String configKey);
}
