package com.notification.engine.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request DTO for the POST /events endpoint.
 * Maps directly to the event ingestion API contract.
 */
public class EventRequest {

    @NotBlank(message = "event_id is required")
    private String eventId;

    @NotBlank(message = "user_id is required")
    private String userId;

    @NotBlank(message = "event_type is required")
    private String eventType;

    @NotBlank(message = "message is required")
    private String message;

    @NotBlank(message = "source is required")
    private String source;

    /** Optional priority hint: LOW, MEDIUM, HIGH, CRITICAL */
    private String priorityHint;

    @NotNull(message = "timestamp is required")
    private String timestamp;

    @NotBlank(message = "channel is required")
    private String channel;

    /** Optional deduplication key for exact duplicate detection */
    private String dedupeKey;

    /** Optional expiration timestamp (ISO-8601) */
    private String expiresAt;

    /** Optional metadata as JSON string */
    private String metadata;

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

    public String getTimestamp() { return timestamp; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }

    public String getChannel() { return channel; }
    public void setChannel(String channel) { this.channel = channel; }

    public String getDedupeKey() { return dedupeKey; }
    public void setDedupeKey(String dedupeKey) { this.dedupeKey = dedupeKey; }

    public String getExpiresAt() { return expiresAt; }
    public void setExpiresAt(String expiresAt) { this.expiresAt = expiresAt; }

    public String getMetadata() { return metadata; }
    public void setMetadata(String metadata) { this.metadata = metadata; }
}
