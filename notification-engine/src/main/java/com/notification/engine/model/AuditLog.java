package com.notification.engine.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Audit log entry for every notification decision.
 * Provides full explainability and traceability.
 */
@Entity
@Table(name = "audit_logs")
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private String eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision", nullable = false)
    private Decision decision;

    @Column(name = "explanation", nullable = false, length = 2000)
    private String explanation;

    @Column(name = "timestamp", nullable = false)
    private Instant timestamp;

    /** Whether the Python AI service was unavailable and fallback logic was used */
    @Column(name = "fallback_used", nullable = false)
    private boolean fallbackUsed;

    @Column(name = "priority_score")
    private Double priorityScore;

    @Column(name = "processing_time_ms")
    private Long processingTimeMs;

    public AuditLog() {
        this.timestamp = Instant.now();
    }

    // --- Getters and Setters ---

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public Decision getDecision() { return decision; }
    public void setDecision(Decision decision) { this.decision = decision; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }

    public boolean isFallbackUsed() { return fallbackUsed; }
    public void setFallbackUsed(boolean fallbackUsed) { this.fallbackUsed = fallbackUsed; }

    public Double getPriorityScore() { return priorityScore; }
    public void setPriorityScore(Double priorityScore) { this.priorityScore = priorityScore; }

    public Long getProcessingTimeMs() { return processingTimeMs; }
    public void setProcessingTimeMs(Long processingTimeMs) { this.processingTimeMs = processingTimeMs; }
}
