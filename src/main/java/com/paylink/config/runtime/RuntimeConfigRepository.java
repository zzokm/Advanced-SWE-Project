package com.paylink.config.runtime;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RuntimeConfigRepository extends JpaRepository<RuntimeConfigEntity, UUID> {

    Optional<RuntimeConfigEntity> findByConfigKey(String configKey);
}
