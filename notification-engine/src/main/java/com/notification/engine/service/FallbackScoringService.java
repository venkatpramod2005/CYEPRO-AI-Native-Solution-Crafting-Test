package com.notification.engine.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Fallback scoring service used when the Python AI service is unavailable.
 * Implements rule-based heuristic scoring to ensure the system never drops
 * critical alerts, even during AI service outages.
 */
@Service
public class FallbackScoringService {

    private static final Logger log = LoggerFactory.getLogger(FallbackScoringService.class);

    /**
     * Compute a heuristic priority score based on event attributes.
     * Score ranges from 0.0 (lowest priority) to 1.0 (highest priority).
     *
     * Heuristic factors:
     *  - event_type keywords (critical, alert, security → high)
     *  - priority_hint if provided
     *  - channel urgency (push > SMS > email > in-app)
     *  - message length as a weak signal
     */
    public double computeFallbackScore(String eventType, String message,
                                       String priorityHint, String channel) {
        log.info("Using fallback scoring for event_type={}", eventType);
        double score = 0.5; // base score

        // Factor 1: Event type keywords
        String typeLower = eventType != null ? eventType.toLowerCase() : "";
        if (typeLower.contains("critical") || typeLower.contains("emergency")) {
            score += 0.4;
        } else if (typeLower.contains("alert") || typeLower.contains("security")) {
            score += 0.3;
        } else if (typeLower.contains("warning")) {
            score += 0.15;
        } else if (typeLower.contains("promotion") || typeLower.contains("marketing")) {
            score -= 0.2;
        } else if (typeLower.contains("info") || typeLower.contains("digest")) {
            score -= 0.1;
        }

        // Factor 2: Priority hint
        if (priorityHint != null) {
            switch (priorityHint.toUpperCase()) {
                case "CRITICAL" -> score += 0.3;
                case "HIGH"     -> score += 0.2;
                case "MEDIUM"   -> score += 0.0;
                case "LOW"      -> score -= 0.15;
            }
        }

        // Factor 3: Channel urgency
        if (channel != null) {
            switch (channel.toLowerCase()) {
                case "push" -> score += 0.05;
                case "sms"  -> score += 0.03;
                case "email" -> score += 0.0;
                case "in-app" -> score -= 0.05;
            }
        }

        // Clamp to [0.0, 1.0]
        return Math.max(0.0, Math.min(1.0, score));
    }
}
