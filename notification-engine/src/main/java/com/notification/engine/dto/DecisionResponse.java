package com.notification.engine.dto;

/**
 * Response DTO for notification decision results.
 * Returned by POST /events and GET /decision/{eventId}.
 */
public class DecisionResponse {

    private String eventId;
    private String decision;
    private String explanation;
    private Double priorityScore;
    private boolean fallbackUsed;
    private Long processingTimeMs;

    public DecisionResponse() {}

    public DecisionResponse(String eventId, String decision, String explanation,
                            Double priorityScore, boolean fallbackUsed, Long processingTimeMs) {
        this.eventId = eventId;
        this.decision = decision;
        this.explanation = explanation;
        this.priorityScore = priorityScore;
        this.fallbackUsed = fallbackUsed;
        this.processingTimeMs = processingTimeMs;
    }

    // --- Getters and Setters ---

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }

    public String getDecision() { return decision; }
    public void setDecision(String decision) { this.decision = decision; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }

    public Double getPriorityScore() { return priorityScore; }
    public void setPriorityScore(Double priorityScore) { this.priorityScore = priorityScore; }

    public boolean isFallbackUsed() { return fallbackUsed; }
    public void setFallbackUsed(boolean fallbackUsed) { this.fallbackUsed = fallbackUsed; }

    public Long getProcessingTimeMs() { return processingTimeMs; }
    public void setProcessingTimeMs(Long processingTimeMs) { this.processingTimeMs = processingTimeMs; }
}
