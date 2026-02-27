package com.notification.engine.service;

import com.notification.engine.model.AuditLog;
import com.notification.engine.model.Decision;
import com.notification.engine.repository.AuditLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Service for recording and querying audit log entries.
 * Every notification decision is logged for explainability and compliance.
 */
@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    /**
     * Record a decision in the audit log.
     */
    public void logDecision(String eventId, Decision decision, String explanation,
                            boolean fallbackUsed, Double priorityScore, Long processingTimeMs) {
        AuditLog entry = new AuditLog();
        entry.setEventId(eventId);
        entry.setDecision(decision);
        entry.setExplanation(explanation);
        entry.setFallbackUsed(fallbackUsed);
        entry.setPriorityScore(priorityScore);
        entry.setProcessingTimeMs(processingTimeMs);

        auditLogRepository.save(entry);
        log.info("Audit logged: event={} decision={} fallback={}", eventId, decision, fallbackUsed);
    }

    /**
     * Retrieve all audit entries for a specific event.
     */
    public List<AuditLog> getAuditForEvent(String eventId) {
        return auditLogRepository.findByEventIdOrderByTimestampDesc(eventId);
    }
}
