package com.notification.engine.dto;

/**
 * Response DTO for the GET /metrics endpoint.
 * Provides operational metrics for monitoring and alerting.
 */
public class MetricsResponse {

    private long totalEventsProcessed;
    private long nowCount;
    private long laterCount;
    private long neverCount;
    private double suppressionRate;
    private double duplicateRate;
    private double fallbackRate;
    private double averageDecisionLatencyMs;
    private long notificationsSent;

    // --- Getters and Setters ---

    public long getTotalEventsProcessed() { return totalEventsProcessed; }
    public void setTotalEventsProcessed(long totalEventsProcessed) { this.totalEventsProcessed = totalEventsProcessed; }

    public long getNowCount() { return nowCount; }
    public void setNowCount(long nowCount) { this.nowCount = nowCount; }

    public long getLaterCount() { return laterCount; }
    public void setLaterCount(long laterCount) { this.laterCount = laterCount; }

    public long getNeverCount() { return neverCount; }
    public void setNeverCount(long neverCount) { this.neverCount = neverCount; }

    public double getSuppressionRate() { return suppressionRate; }
    public void setSuppressionRate(double suppressionRate) { this.suppressionRate = suppressionRate; }

    public double getDuplicateRate() { return duplicateRate; }
    public void setDuplicateRate(double duplicateRate) { this.duplicateRate = duplicateRate; }

    public double getFallbackRate() { return fallbackRate; }
    public void setFallbackRate(double fallbackRate) { this.fallbackRate = fallbackRate; }

    public double getAverageDecisionLatencyMs() { return averageDecisionLatencyMs; }
    public void setAverageDecisionLatencyMs(double averageDecisionLatencyMs) { this.averageDecisionLatencyMs = averageDecisionLatencyMs; }

    public long getNotificationsSent() { return notificationsSent; }
    public void setNotificationsSent(long notificationsSent) { this.notificationsSent = notificationsSent; }
}
