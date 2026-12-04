package com.examportal.audit;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.examportal.common.Inputs;

@RestController
@RequestMapping("/audit")
@PreAuthorize("hasRole('ADMIN')")
public class AuditController {

    private static final int MAX_PAGE_SIZE = 200;

    private final AuditLogRepository repository;

    public AuditController(AuditLogRepository repository) {
        this.repository = repository;
    }

    public record AuditLogView(Long id, LocalDateTime occurredAt, Long actorId, String actorEmail, String actorRole,
            String action, String entityType, Long entityId, String details, String ipAddress) {

        static AuditLogView from(AuditLog log) {
            return new AuditLogView(log.getId(), log.getOccurredAt(), log.getActorId(), log.getActorEmail(),
                    log.getActorRole(), log.getAction(), log.getEntityType(), log.getEntityId(), log.getDetails(),
                    log.getIpAddress());
        }
    }

    @GetMapping("/logs")
    public Map<String, Object> logs(@RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size, @RequestParam(required = false) String action) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "id"));
        String actionFilter = Inputs.clean(action);
        Page<AuditLog> result = actionFilter == null
                ? repository.findAll(pageable)
                : repository.findByAction(actionFilter.toUpperCase(), pageable);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("logs", result.map(AuditLogView::from).getContent());
        body.put("page", result.getNumber());
        body.put("size", result.getSize());
        body.put("total", result.getTotalElements());
        return body;
    }
}
