package com.notification.engine.service;

import com.notification.engine.model.UserHistory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Alert fatigue mitigation service.
 * Implements per-user counters, cooldowns, frequency caps, and
 * channel-level caps using in-memory state (Redis mock).
 *
 * Critical alerts bypass all fatigue restrictions.
 */
@Service
public class AlertFatigueService {

    private static final Logger log = LoggerFactory.getLogger(AlertFatigueService.class);

    /** In-memory user history store (Redis mock) */
    private final ConcurrentHashMap<String, UserHistory> userHistoryStore = new ConcurrentHashMap<>();

    private final int maxNotificationsPerHour;
    private final int cooldownSeconds;
    private final int channelCapPerHour;
    private final boolean criticalBypass;

    public AlertFatigueService(
            @Value("${fatigue.max-notifications-per-hour}") int maxNotificationsPerHour,
            @Value("${fatigue.cooldown-seconds}") int cooldownSeconds,
            @Value("${fatigue.channel-cap-per-hour}") int channelCapPerHour,
            @Value("${fatigue.critical-bypass}") boolean criticalBypass) {
        this.maxNotificationsPerHour = maxNotificationsPerHour;
        this.cooldownSeconds = cooldownSeconds;
        this.channelCapPerHour = channelCapPerHour;
        this.criticalBypass = criticalBypass;
    }

    /**
     * Check if a notification should be suppressed due to alert fatigue.
     *
     * @param userId    the target user
     * @param channel   delivery channel (push/email/SMS/in-app)
     * @param eventType event type, checked for critical bypass
     * @param priorityScore resolved priority score (0–1)
     * @return FatigueResult with suppression status and reason
     */
    public FatigueResult checkFatigue(String userId, String channel,
                                       String eventType, double priorityScore) {
        // Critical alerts bypass all fatigue restrictions
        if (criticalBypass && isCritical(eventType, priorityScore)) {
            log.info("Critical alert bypasses fatigue restrictions for user={}", userId);
            return new FatigueResult(false, "Critical alert — fatigue bypass");
        }

        UserHistory history = userHistoryStore.computeIfAbsent(userId, UserHistory::new);
        history.resetIfWindowExpired();

        // Check 1: Hourly notification cap
        if (history.getHourlyCount() >= maxNotificationsPerHour) {
            log.info("User {} exceeded hourly cap ({}/{})", userId,
                    history.getHourlyCount(), maxNotificationsPerHour);
            return new FatigueResult(true,
                    String.format("Hourly cap exceeded: %d/%d notifications",
                            history.getHourlyCount(), maxNotificationsPerHour));
        }

        // Check 2: Cooldown window
        Instant lastTime = history.getLastNotificationTime();
        if (lastTime != null) {
            long secondsSinceLast = Duration.between(lastTime, Instant.now()).getSeconds();
            if (secondsSinceLast < cooldownSeconds) {
                log.info("User {} in cooldown window ({}/{}s)", userId,
                        secondsSinceLast, cooldownSeconds);
                return new FatigueResult(true,
                        String.format("Cooldown active: %ds since last notification (requires %ds)",
                                secondsSinceLast, cooldownSeconds));
            }
        }

        // Check 3: Per-channel cap
        if (history.getChannelCount(channel) >= channelCapPerHour) {
            log.info("User {} exceeded channel cap for {} ({}/{})", userId, channel,
                    history.getChannelCount(channel), channelCapPerHour);
            return new FatigueResult(true,
                    String.format("Channel cap exceeded for %s: %d/%d",
                            channel, history.getChannelCount(channel), channelCapPerHour));
        }

        // Check 4: Noise reduction for promotions
        if (isPromotional(eventType) && history.getHourlyCount() > maxNotificationsPerHour / 2) {
            log.info("Promotional notification suppressed for user {} (noise reduction)", userId);
            return new FatigueResult(true,
                    "Promotional notification suppressed — noise reduction active");
        }

        return new FatigueResult(false, "Fatigue checks passed");
    }

    /**
     * Record that a notification was sent, updating the user's counters.
     */
    public void recordNotification(String userId, String channel) {
        UserHistory history = userHistoryStore.computeIfAbsent(userId, UserHistory::new);
        history.incrementHourlyCount();
        history.incrementChannelCount(channel);
        history.setLastNotificationTime(Instant.now());
    }

    private boolean isCritical(String eventType, double priorityScore) {
        if (eventType != null) {
            String lower = eventType.toLowerCase();
            if (lower.contains("critical") || lower.contains("emergency")
                    || lower.contains("security")) {
                return true;
            }
        }
        return priorityScore >= 0.9;
    }

    private boolean isPromotional(String eventType) {
        if (eventType == null) return false;
        String lower = eventType.toLowerCase();
        return lower.contains("promotion") || lower.contains("marketing")
                || lower.contains("offer") || lower.contains("deal");
    }

    /**
     * Result of a fatigue check.
     */
    public record FatigueResult(boolean suppressed, String reason) {}
}
