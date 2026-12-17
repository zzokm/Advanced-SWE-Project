package com.paylink.audit.api;

import java.util.List;
import java.util.UUID;

/** Read-only audit history of one entity. Writing is only possible through {@link AuditPort}. */
public interface AuditHistoryPort {

    List<AuditView> historyOf(UUID entityId);
}
