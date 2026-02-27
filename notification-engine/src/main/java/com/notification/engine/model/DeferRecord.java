package com.notification.engine.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Record of a deferred notification.
 * When the decision engine returns LATER, a DeferRecord is created
 * with a scheduled re-evaluation time. A background scheduler
 * processes these records periodically.
 */
@Entity
@Table(name = "defer_records")
public class DeferRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false)
    private String eventId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "scheduled_time", nullable = false)
    private Instant scheduledTime;

    /** Number of times this event has been re-evaluated */
    @Column(name = "retry_count", nullable = false)
    private int retryCount = 0;

    /** Whether this deferred record has been processed */
    @Column(name = "processed", nullable = false)
    private boolean processed = false;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public DeferRecord() {
        this.createdAt = Instant.now();
    }

    // --- Getters and Setters ---

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public Instant getScheduledTime() { return scheduledTime; }
    public void setScheduledTime(Instant scheduledTime) { this.scheduledTime = scheduledTime; }

    public int getRetryCount() { return retryCount; }
    public void setRetryCount(int retryCount) { this.retryCount = retryCount; }

    public boolean isProcessed() { return processed; }
    public void setProcessed(boolean processed) { this.processed = processed; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
