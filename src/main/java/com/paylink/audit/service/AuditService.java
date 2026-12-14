package com.paylink.audit.service;

import com.paylink.audit.api.AuditEntry;
import com.paylink.audit.api.AuditPort;
import com.paylink.audit.persistence.AuditLogEntity;
import com.paylink.audit.persistence.AuditLogRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Writes audit_log rows. Joins the caller's transaction when there is one. */
@Service
public class AuditService implements AuditPort {

    /** audit_log.reason is VARCHAR(255). A long reason must not make the audited action fail. */
    private static final int REASON_MAX_LENGTH = 255;

    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void record(AuditEntry entry) {
        repository.save(
                new AuditLogEntity(
                        entry.actorType(),
                        entry.actorId(),
                        entry.action(),
                        entry.entityType(),
                        entry.entityId(),
                        truncate(entry.reason()),
                        entry.metadata(),
                        Instant.now()));
    }

    private static String truncate(String reason) {
        if (reason == null || reason.length() <= REASON_MAX_LENGTH) {
            return reason;
        }
        return reason.substring(0, REASON_MAX_LENGTH);
    }
}
