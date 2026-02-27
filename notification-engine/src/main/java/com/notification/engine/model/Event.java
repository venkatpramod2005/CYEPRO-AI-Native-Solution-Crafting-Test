package com.notification.engine.model;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Persistent entity representing an incoming notification event.
 * Stores all fields from the ingestion API plus the computed decision.
 */
@Entity
@Table(name = "events")
public class Event {

    @Id
    @Column(name = "event_id", nullable = false, unique = true)
    private String eventId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "message", nullable = false, length = 2000)
    private String message;

    @Column(name = "source", nullable = false)
    private String source;

    @Column(name = "priority_hint")
    private String priorityHint;

    @Column(name = "timestamp", nullable = false)
    private Instant timestamp;

    @Column(name = "channel", nullable = false)
    private String channel;

    @Column(name = "dedupe_key")
    private String dedupeKey;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "metadata", length = 4000)
    private String metadata;

    @Column(name = "content_hash")
    private String contentHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "decision")
    private Decision decision;

    @Column(name = "explanation", length = 2000)
    private String explanation;

    @Column(name = "priority_score")
    private Double priorityScore;

    public Event() {}

    // --- Getters and Setters ---

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getEventType() { return eventType; }
    public void setEventType(String eventType) { this.eventType = eventType; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getPriorityHint() { return priorityHint; }
    public void setPriorityHint(String priorityHint) { this.priorityHint = priorityHint; }

    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }

    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }

    public String getDedupeKey() { return dedupeKey; }
    public void setDedupeKey(String dedupeKey) { this.dedupeKey = dedupeKey; }

    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }

    public String getMetadata() { return metadata; }
    public void setMetadata(String metadata) { this.metadata = metadata; }

    public String getContentHash() { return contentHash; }
    public void setContentHash(String contentHash) { this.contentHash = contentHash; }

    public Decision getDecision() { return decision; }
    public void setDecision(Decision decision) { this.decision = decision; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }

    public Double getPriorityScore() { return priorityScore; }
    public void setPriorityScore(Double priorityScore) { this.priorityScore = priorityScore; }
}
