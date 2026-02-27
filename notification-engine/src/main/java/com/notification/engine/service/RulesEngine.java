package com.notification.engine.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.notification.engine.model.Decision;
import com.notification.engine.model.Rule;
import com.notification.engine.repository.RuleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;

/**
 * Dynamic rules engine that evaluates human-configurable rules
 * stored in the database. Rules can be updated at runtime via
 * the /rules API without requiring a redeploy.
 *
 * Supported rule types:
 *  - SUPPRESS:        suppress matching events (decision = NEVER)
 *  - FORCE_NOW:       force matching events to send immediately
 *  - PRIORITY_BOOST:  boost/reduce priority score
 *  - TIME_WINDOW:     suppress events outside allowed time windows
 *  - CHANNEL_PREF:    channel preference overrides
 */
@Service
public class RulesEngine {

    private static final Logger log = LoggerFactory.getLogger(RulesEngine.class);
    private final RuleRepository ruleRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public RulesEngine(RuleRepository ruleRepository) {
        this.ruleRepository = ruleRepository;
    }

    /**
     * Evaluate all active rules against an event.
     *
     * @return RuleResult containing the decision override (if any) and priority adjustment
     */
    public RuleResult evaluate(String eventType, String channel, String source,
                                String priorityHint, double currentScore) {
        List<Rule> activeRules = ruleRepository.findByEnabledTrueOrderByPriorityAsc();
        double scoreAdjustment = 0.0;

        for (Rule rule : activeRules) {
            try {
                Map<String, Object> condition = parseJson(rule.getConditionJson());
                Map<String, Object> action = parseJson(rule.getActionJson());

                if (!matchesCondition(condition, eventType, channel, source, priorityHint)) {
                    continue;
                }

                log.info("Rule '{}' matched for event_type={}", rule.getRuleName(), eventType);

                switch (rule.getRuleType().toUpperCase()) {
                    case "SUPPRESS" -> {
                        // Check if time window restriction applies
                        if (isInTimeWindow(condition)) {
                            return new RuleResult(Decision.NEVER, 0.0,
                                    "Suppressed by rule: " + rule.getRuleName());
                        }
                    }
                    case "FORCE_NOW" -> {
                        return new RuleResult(Decision.NOW, 0.0,
                                "Forced to NOW by rule: " + rule.getRuleName());
                    }
                    case "PRIORITY_BOOST" -> {
                        Object boost = action.get("priority_boost");
                        if (boost instanceof Number) {
                            scoreAdjustment += ((Number) boost).doubleValue();
                        }
                    }
                    case "TIME_WINDOW" -> {
                        if (!isInAllowedTimeWindow(condition)) {
                            return new RuleResult(Decision.LATER, 0.0,
                                    "Deferred by time-window rule: " + rule.getRuleName());
                        }
                    }
                    case "CHANNEL_PREF" -> {
                        // Channel preference rules could redirect channel
                        // For now, we just log and continue
                        log.info("Channel preference rule applied: {}", rule.getRuleName());
                    }
                }
            } catch (Exception e) {
                log.error("Error evaluating rule '{}': {}", rule.getRuleName(), e.getMessage());
            }
        }

        // No hard decision override, return score adjustment
        return new RuleResult(null, scoreAdjustment, null);
    }

    /**
     * Check if the event matches the rule's condition.
     */
    private boolean matchesCondition(Map<String, Object> condition,
                                      String eventType, String channel,
                                      String source, String priorityHint) {
        // Match event_type
        if (condition.containsKey("event_type")) {
            String required = condition.get("event_type").toString();
            if (eventType == null || !eventType.toLowerCase().contains(required.toLowerCase())) {
                return false;
            }
        }

        // Match channel
        if (condition.containsKey("channel")) {
            String required = condition.get("channel").toString();
            if (channel == null || !channel.equalsIgnoreCase(required)) {
                return false;
            }
        }

        // Match source
        if (condition.containsKey("source")) {
            String required = condition.get("source").toString();
            if (source == null || !source.equalsIgnoreCase(required)) {
                return false;
            }
        }

        return true;
    }

    /**
     * Check if the current time falls within a suppression time window.
     * Condition format: {"hour_range": [22, 8]} → suppress from 22:00 to 08:00
     */
    private boolean isInTimeWindow(Map<String, Object> condition) {
        if (!condition.containsKey("hour_range")) {
            return true; // no time restriction, always matches
        }

        @SuppressWarnings("unchecked")
        List<Integer> hourRange = (List<Integer>) condition.get("hour_range");
        if (hourRange.size() != 2) return true;

        int startHour = hourRange.get(0);
        int endHour = hourRange.get(1);
        int currentHour = ZonedDateTime.now(ZoneId.systemDefault()).getHour();

        if (startHour > endHour) {
            // Crosses midnight: e.g., 22 to 8
            return currentHour >= startHour || currentHour < endHour;
        } else {
            return currentHour >= startHour && currentHour < endHour;
        }
    }

    /**
     * Check if current time is within an allowed delivery window.
     * Condition format: {"allowed_hours": [9, 21]} → only deliver 09:00–21:00
     */
    private boolean isInAllowedTimeWindow(Map<String, Object> condition) {
        if (!condition.containsKey("allowed_hours")) {
            return true;
        }

        @SuppressWarnings("unchecked")
        List<Integer> allowedHours = (List<Integer>) condition.get("allowed_hours");
        if (allowedHours.size() != 2) return true;

        int startHour = allowedHours.get(0);
        int endHour = allowedHours.get(1);
        int currentHour = ZonedDateTime.now(ZoneId.systemDefault()).getHour();

        return currentHour >= startHour && currentHour < endHour;
    }

    private Map<String, Object> parseJson(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    /**
     * Result of evaluating rules against an event.
     */
    public record RuleResult(Decision decisionOverride, double scoreAdjustment, String explanation) {}
}
