package com.paylink.audit.service;

import com.paylink.audit.api.AuditRecordView;
import com.paylink.audit.persistence.AuditLogEntity;
import com.paylink.audit.persistence.AuditLogRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Admin search over immutable audit_log rows (FR-25). */
@Service
public class AuditSearchService {

    private final AuditLogRepository repository;

    public AuditSearchService(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<AuditRecordView> search(
            UUID entityId, String entityType, String actorId, Instant from, Instant to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("'from' must not be after 'to'");
        }
        Specification<AuditLogEntity> spec = Specification.where(null);
        if (entityId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("entityId"), entityId));
        }
        if (entityType != null && !entityType.isBlank()) {
            String normalizedType = entityType.trim();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("entityType"), normalizedType));
        }
        if (actorId != null && !actorId.isBlank()) {
            String normalizedActor = actorId.trim();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("actorId"), normalizedActor));
        }
        if (from != null) {
            spec = spec.and(
                    (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), from));
        }
        if (to != null) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("createdAt"), to));
        }
        return repository.findAll(spec, Sort.by(Sort.Direction.ASC, "createdAt")).stream()
                .map(
                        row ->
                                new AuditRecordView(
                                        row.getId(),
                                        row.getActorType(),
                                        row.getActorId(),
                                        row.getAction(),
                                        row.getEntityType(),
                                        row.getEntityId(),
                                        row.getReason(),
                                        row.getMetadata(),
                                        row.getCreatedAt()))
                .toList();
    }
}
