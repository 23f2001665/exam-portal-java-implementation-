package com.examportal.audit;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.examportal.security.AuthUser;

@Service
public class AuditService {

    private final AuditLogRepository repository;
    private final Clock clock;

    public AuditService(AuditLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /**
     * Records an action by a known user. Joins the caller's transaction, so the audit row is
     * committed or rolled back together with the change it describes.
     */
    @Transactional
    public void record(AuthUser actor, AuditAction action, String entityType, Long entityId, String details) {
        save(actor.id(), actor.email(), actor.role().value(), action, entityType, entityId, details);
    }

    /** Records an action where there is no authenticated user, such as a failed login. */
    @Transactional
    public void recordAnonymous(String email, AuditAction action, String details) {
        save(null, email, null, action, null, null, details);
    }

    private void save(Long actorId, String actorEmail, String actorRole, AuditAction action, String entityType,
            Long entityId, String details) {
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        repository.save(new AuditLog(now, actorId, actorEmail, actorRole, action, entityType, entityId, details,
                clientAddress()));
    }

    private static String clientAddress() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            HttpServletRequest request = attributes.getRequest();
            return request.getRemoteAddr();
        }
        return null;
    }
}
