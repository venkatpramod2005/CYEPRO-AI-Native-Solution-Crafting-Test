package com.notification.engine.model;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * In-memory user history tracker for alert fatigue mitigation.
 * Tracks per-user notification counters, cooldowns, and channel caps.
 * This serves as the Redis mock — all counters are in-memory.
 */
public class UserHistory {

    private final String userId;

    /** Total notifications sent in the current hour window */
    private final AtomicInteger hourlyCount = new AtomicInteger(0);

    /** Per-channel notification counts in the current hour */
    private final ConcurrentHashMap<String, AtomicInteger> channelCounts = new ConcurrentHashMap<>();

    /** Timestamp of the last notification sent */
    private volatile Instant lastNotificationTime;

    /** Start of the current hourly window */
    private volatile Instant windowStart;

    public UserHistory(String userId) {
        this.userId = userId;
        this.windowStart = Instant.now();
    }

    public String getUserId() { return userId; }

    public int getHourlyCount() { return hourlyCount.get(); }

    public int incrementHourlyCount() { return hourlyCount.incrementAndGet(); }

    public int getChannelCount(String channel) {
        AtomicInteger count = channelCounts.get(channel);
        return count != null ? count.get() : 0;
    }

    public int incrementChannelCount(String channel) {
        return channelCounts
                .computeIfAbsent(channel, k -> new AtomicInteger(0))
                .incrementAndGet();
    }

    public Instant getLastNotificationTime() { return lastNotificationTime; }

    public void setLastNotificationTime(Instant time) { this.lastNotificationTime = time; }

    public Instant getWindowStart() { return windowStart; }

    /**
     * Reset hourly counters when the window has expired.
     */
    public void resetIfWindowExpired() {
        Instant now = Instant.now();
        if (windowStart.plusSeconds(3600).isBefore(now)) {
            hourlyCount.set(0);
            channelCounts.clear();
            windowStart = now;
        }
    }
}
