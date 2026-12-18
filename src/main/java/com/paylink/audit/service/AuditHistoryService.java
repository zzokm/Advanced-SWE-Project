package com.paylink.audit.service;

import com.paylink.audit.api.AuditHistoryPort;
import com.paylink.audit.api.AuditView;
import com.paylink.audit.persistence.AuditLogEntity;
import com.paylink.audit.persistence.AuditLogRepository;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Read-only query service that returns chronological audit history for an entity (FR-25). */
@Service
public class AuditHistoryService implements AuditHistoryPort {

    private final AuditLogRepository repository;

    public AuditHistoryService(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<AuditView> historyOf(UUID entityId) {
        return repository.findByEntityId(entityId).stream()
                .sorted(Comparator.comparing(AuditLogEntity::getCreatedAt))
                .map(
                        row ->
                                new AuditView(
                                        row.getActorType(),
                                        row.getActorId(),
                                        row.getAction(),
                                        row.getReason(),
                                        row.getCreatedAt()))
                .toList();
    }
}
