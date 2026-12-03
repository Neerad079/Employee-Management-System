package employee.managment.audit;

import employee.managment.audit.dto.AuditLogResponse;
import employee.managment.auth.CustomUserDetails;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class AuditService {

    private static final int MAX_DETAILS_LENGTH = 1000;
    private static final int DEFAULT_PAGE_SIZE = 25;
    private static final int MAX_PAGE_SIZE = 100;

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    /**
     * Records an audit entry deriving the actor from the current SecurityContext.
     */
    @Transactional
    public void record(AuditAction action, String entityType, Long entityId, String details) {
        ActorInfo actor = resolveCurrentActor();
        recordWithActor(actor.userId(), actor.email(), action, entityType, entityId, details);
    }

    /**
     * Records an audit entry using an explicit actor (used by login events and password updates).
     */
    @Transactional
    public void recordWithActor(
            Long actorUserId,
            String actorEmail,
            AuditAction action,
            String entityType,
            Long entityId,
            String details) {

        String normalizedEmail = (actorEmail == null || actorEmail.isBlank()) ? "SYSTEM" : actorEmail.trim();
        AuditLog entry = AuditLog.builder()
                .actorUserId(actorUserId)
                .actorEmail(normalizedEmail)
                .action(action)
                .entityType(entityType)
                .entityId(entityId)
                .details(truncate(details))
                .build();
        auditLogRepository.save(entry);
    }

    @PreAuthorize("hasRole('HR')")
    public Page<AuditLogResponse> getAuditLogs(AuditAction action, String entityType, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(safePage, safeSize);

        String normalizedEntity = (entityType == null || entityType.isBlank()) ? null : entityType.trim();

        Page<AuditLog> result;
        if (action != null && normalizedEntity != null) {
            result = auditLogRepository.findByActionAndEntityTypeIgnoreCaseOrderByCreatedAtDescIdDesc(
                    action, normalizedEntity, pageable);
        } else if (action != null) {
            result = auditLogRepository.findByActionOrderByCreatedAtDescIdDesc(action, pageable);
        } else if (normalizedEntity != null) {
            result = auditLogRepository.findByEntityTypeIgnoreCaseOrderByCreatedAtDescIdDesc(normalizedEntity, pageable);
        } else {
            result = auditLogRepository.findAllByOrderByCreatedAtDescIdDesc(pageable);
        }

        return result.map(AuditLogResponse::from);
    }

    @PreAuthorize("hasRole('HR')")
    public List<AuditLogResponse> getRecentLogs() {
        return auditLogRepository.findTop10ByOrderByCreatedAtDescIdDesc()
                .stream()
                .map(AuditLogResponse::from)
                .toList();
    }

    @PreAuthorize("hasRole('HR')")
    public List<String> getEntityTypes() {
        return auditLogRepository.findDistinctEntityTypes();
    }

    private ActorInfo resolveCurrentActor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return new ActorInfo(null, "SYSTEM");
        }
        if (authentication.getPrincipal() instanceof CustomUserDetails customUser) {
            return new ActorInfo(customUser.getUserId(), customUser.getEmail());
        }
        return new ActorInfo(null, authentication.getName());
    }

    private String truncate(String details) {
        if (details == null) {
            return null;
        }
        String trimmed = details.trim();
        if (trimmed.length() <= MAX_DETAILS_LENGTH) {
            return trimmed;
        }
        return trimmed.substring(0, MAX_DETAILS_LENGTH - 3) + "...";
    }

    private record ActorInfo(Long userId, String email) {
    }
}
