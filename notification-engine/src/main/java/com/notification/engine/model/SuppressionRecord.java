package com.notification.engine.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Record of a suppressed notification.
 * Created when the decision engine returns NEVER, documenting
 * the reason the notification was suppressed.
 */
@Entity
@Table(name = "suppression_records")
public class SuppressionRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private String eventId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    /** Reason for suppression: EXPIRED, EXACT_DUPLICATE, NEAR_DUPLICATE, FATIGUE, RULE */
    @Column(name = "reason", nullable = false)
    private String reason;

    @Column(name = "details", length = 2000)
    private String details;

    @Column(name = "suppressed_at", nullable = false)
    private Instant suppressedAt;

    public SuppressionRecord() {
        this.suppressedAt = Instant.now();
    }

    // --- Getters and Setters ---

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }

    public Instant getSuppressedAt() { return suppressedAt; }
    public void setSuppressedAt(Instant suppressedAt) { this.suppressedAt = suppressedAt; }
}
