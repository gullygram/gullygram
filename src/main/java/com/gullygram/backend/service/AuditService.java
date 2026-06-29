package com.gullygram.backend.service;

import com.gullygram.backend.entity.AuditLog;
import com.gullygram.backend.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Records admin/operator actions for the society audit trail (best-effort, never blocks the action). */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuditService {

    private final AuditLogRepository repo;

    @Transactional
    public void log(UUID academyId, UUID actorId, String action, String entityType, UUID entityId, String detail) {
        try {
            repo.save(AuditLog.builder()
                    .academyId(academyId).actorId(actorId).action(action)
                    .entityType(entityType).entityId(entityId).detail(detail).build());
        } catch (Exception e) {
            log.warn("Audit log failed for {}: {}", action, e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<AuditEntry> recent(UUID academyId, int limit) {
        return repo.findByAcademyIdOrderByCreatedAtDesc(academyId, PageRequest.of(0, limit))
                .map(a -> new AuditEntry(a.getAction(), a.getEntityType(), a.getEntityId(), a.getDetail(), a.getActorId(), a.getCreatedAt()))
                .getContent();
    }

    @Transactional(readOnly = true)
    public long count(UUID academyId, String action) {
        return repo.countByAcademyIdAndAction(academyId, action);
    }

    public record AuditEntry(String action, String entityType, UUID entityId, String detail, UUID actorId, java.time.LocalDateTime at) {}
}
