package com.paylink.config.runtime;

import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
import com.paylink.config.ActorContext;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores the values an admin changes at runtime (FR-24). Every change and reset is audited with the
 * actor, the reason and the old and new value (FR-25), in the same transaction.
 */
@Service
public class RuntimeConfigService implements RuntimeConfigPort {

    /** audit_log.reason is VARCHAR(255). */
    private static final int REASON_MAX_LENGTH = 255;

    private final RuntimeConfigRepository repository;
    private final AuditPort audit;

    public RuntimeConfigService(RuntimeConfigRepository repository, AuditPort audit) {
        this.repository = repository;
        this.audit = audit;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> get(String key) {
        return repository.findByConfigKey(key).map(RuntimeConfigEntity::getConfigValue);
    }

    @Transactional(readOnly = true)
    public List<ConfigEntryView> overrides() {
        return repository.findAll().stream()
                .sorted(Comparator.comparing(RuntimeConfigEntity::getConfigKey))
                .map(ConfigEntryView::of)
                .toList();
    }

    @Transactional
    public ConfigEntryView update(String key, String value, String reason) {
        String cleanReason = requiredReason(reason);
        String normalized = ConfigKeys.normalize(key, value);
        Optional<RuntimeConfigEntity> existing = repository.findByConfigKey(key);
        String previous = existing.map(RuntimeConfigEntity::getConfigValue).orElse(null);
        String actor = actorId();

        RuntimeConfigEntity saved;
        if (existing.isPresent()) {
            existing.get().change(normalized, actor);
            saved = repository.save(existing.get());
        } else {
            saved = repository.save(new RuntimeConfigEntity(key, normalized, actor));
        }
        audit.record(
                AuditEntry.byCurrentActor("CONFIG_UPDATED", "CONFIG", saved.getId(), cleanReason)
                        .withMetadata(change(key, previous, normalized)));
        return ConfigEntryView.of(saved);
    }

    /** Removes the runtime value, so the value from the configuration files applies again. */
    @Transactional
    public void reset(String key, String reason) {
        String cleanReason = requiredReason(reason);
        RuntimeConfigEntity existing =
                repository
                        .findByConfigKey(key)
                        .orElseThrow(() -> new ConfigOverrideNotFoundException(key));
        repository.delete(existing);
        audit.record(
                AuditEntry.byCurrentActor("CONFIG_RESET", "CONFIG", existing.getId(), cleanReason)
                        .withMetadata(change(key, existing.getConfigValue(), null)));
    }

    private static String requiredReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw new InvalidConfigException("A reason is required for a configuration change");
        }
        String trimmed = reason.trim();
        if (trimmed.length() > REASON_MAX_LENGTH) {
            throw new InvalidConfigException(
                    "The reason must be at most " + REASON_MAX_LENGTH + " characters");
        }
        return trimmed;
    }

    private static String actorId() {
        return ActorContext.current().map(actor -> actor.id()).orElse("system");
    }

    /** Keys and values are checked before this is built, so they contain no quotes. */
    private static String change(String key, String oldValue, String newValue) {
        return "{\"key\":\"" + key + "\",\"old\":" + quoted(oldValue) + ",\"new\":" + quoted(newValue) + "}";
    }

    private static String quoted(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }
}
