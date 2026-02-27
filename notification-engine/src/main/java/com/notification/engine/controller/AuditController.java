package com.notification.engine.controller;

import com.notification.engine.model.AuditLog;
import com.notification.engine.service.AuditService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST controller for audit log queries.
 *
 * Endpoints:
 *   GET /audit/{eventId} → retrieve audit trail for a specific event
 */
@RestController
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * Get the full audit trail for a specific event.
     * Returns all decision records including fallback usage and timing.
     */
    @GetMapping("/audit/{eventId}")
    public ResponseEntity<?> getAudit(@PathVariable String eventId) {
        List<AuditLog> entries = auditService.getAuditForEvent(eventId);
        if (entries.isEmpty()) {
            return ResponseEntity.status(404)
                    .body(Map.of("error", "No audit entries found for event: " + eventId));
        }
        return ResponseEntity.ok(entries);
    }
}
