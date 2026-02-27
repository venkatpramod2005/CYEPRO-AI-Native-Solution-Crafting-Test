package com.notification.engine.service;

import com.notification.engine.dto.MetricsResponse;
import com.notification.engine.model.Decision;
import com.notification.engine.repository.AuditLogRepository;
import com.notification.engine.repository.EventRepository;
import com.notification.engine.repository.SuppressionRecordRepository;
import org.springframework.stereotype.Service;

/**
 * Service for computing operational metrics.
 * Aggregates data from repositories to produce monitoring-ready statistics.
 */
@Service
public class MetricsService {

    private final EventRepository eventRepository;
    private final AuditLogRepository auditLogRepository;
    private final SuppressionRecordRepository suppressionRecordRepository;

    public MetricsService(EventRepository eventRepository,
                          AuditLogRepository auditLogRepository,
                          SuppressionRecordRepository suppressionRecordRepository) {
        this.eventRepository = eventRepository;
        this.auditLogRepository = auditLogRepository;
        this.suppressionRecordRepository = suppressionRecordRepository;
    }

    /**
     * Compute current system metrics.
     */
    public MetricsResponse getMetrics() {
        MetricsResponse metrics = new MetricsResponse();

        long total = eventRepository.countProcessed();
        long nowCount = eventRepository.countByDecision(Decision.NOW);
        long laterCount = eventRepository.countByDecision(Decision.LATER);
        long neverCount = eventRepository.countByDecision(Decision.NEVER);

        metrics.setTotalEventsProcessed(total);
        metrics.setNowCount(nowCount);
        metrics.setLaterCount(laterCount);
        metrics.setNeverCount(neverCount);

        // Suppression rate = NEVER / total
        metrics.setSuppressionRate(total > 0 ? (double) neverCount / total : 0.0);

        // Duplicate rate from suppression records
        long duplicateCount = suppressionRecordRepository.countByReason("EXACT_DUPLICATE")
                + suppressionRecordRepository.countByReason("NEAR_DUPLICATE");
        metrics.setDuplicateRate(total > 0 ? (double) duplicateCount / total : 0.0);

        // Fallback rate
        long fallbackCount = auditLogRepository.countByFallbackUsedTrue();
        metrics.setFallbackRate(total > 0 ? (double) fallbackCount / total : 0.0);

        // Average decision latency
        Double avgLatency = auditLogRepository.averageProcessingTimeMs();
        metrics.setAverageDecisionLatencyMs(avgLatency != null ? avgLatency : 0.0);

        // Notifications sent = NOW decisions
        metrics.setNotificationsSent(nowCount);

        return metrics;
    }
}
