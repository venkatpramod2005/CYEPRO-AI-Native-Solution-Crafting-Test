package com.notification.engine.service;

import com.notification.engine.dto.DecisionResponse;
import com.notification.engine.dto.EventRequest;
import com.notification.engine.model.*;
import com.notification.engine.repository.EventRepository;
import com.notification.engine.repository.SuppressionRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Core Decision Engine — the central orchestrator for notification prioritization.
 *
 * Decision flow:
 * 1. Expiration check → if expired, NEVER
 * 2. Exact duplicate detection → if duplicate, NEVER
 * 3. Near-duplicate detection → if near-duplicate, NEVER
 * 4. Alert fatigue check → if fatigued, LATER or NEVER
 * 5. Rules engine evaluation → may override decision
 * 6. Priority resolution → combine hint + ML score + rules
 * 7. Final decision: NOW / LATER / NEVER
 *
 * Fallback: if Python AI service is unavailable, uses rule-based scoring.
 */
@Service
public class DecisionEngine {

    private static final Logger log = LoggerFactory.getLogger(DecisionEngine.class);

    // Priority thresholds for decision boundaries
    private static final double NOW_THRESHOLD = 0.6;
    private static final double LATER_THRESHOLD = 0.3;
    private static final long DEFER_DELAY_SECONDS = 300; // 5 minutes

    private final EventRepository eventRepository;
    private final SuppressionRecordRepository suppressionRecordRepository;
    private final DuplicateDetectionService duplicateDetectionService;
    private final AlertFatigueService alertFatigueService;
    private final RulesEngine rulesEngine;
    private final PythonAIClient pythonAIClient;
    private final FallbackScoringService fallbackScoringService;
    private final DeferSchedulerService deferSchedulerService;
    private final AuditService auditService;

    public DecisionEngine(EventRepository eventRepository,
                          SuppressionRecordRepository suppressionRecordRepository,
                          DuplicateDetectionService duplicateDetectionService,
                          AlertFatigueService alertFatigueService,
                          RulesEngine rulesEngine,
                          PythonAIClient pythonAIClient,
                          FallbackScoringService fallbackScoringService,
                          DeferSchedulerService deferSchedulerService,
                          AuditService auditService) {
        this.eventRepository = eventRepository;
        this.suppressionRecordRepository = suppressionRecordRepository;
        this.duplicateDetectionService = duplicateDetectionService;
        this.alertFatigueService = alertFatigueService;
        this.rulesEngine = rulesEngine;
        this.pythonAIClient = pythonAIClient;
        this.fallbackScoringService = fallbackScoringService;
        this.deferSchedulerService = deferSchedulerService;
        this.auditService = auditService;
    }

    /**
     * Process an incoming notification event through the full decision pipeline.
     *
     * @param request the incoming event request
     * @return DecisionResponse with the decision, explanation, and metadata
     */
    public DecisionResponse processEvent(EventRequest request) {
        long startTime = System.currentTimeMillis();
        boolean fallbackUsed = false;
        StringBuilder explanation = new StringBuilder();

        // --- Step 0: Build and persist the Event entity ---
        Event event = buildEvent(request);
        String contentHash = duplicateDetectionService.generateContentHash(
                request.getMessage(), request.getSource());
        event.setContentHash(contentHash);

        // --- Step 1: Expiration Check ---
        if (event.getExpiresAt() != null && event.getExpiresAt().isBefore(Instant.now())) {
            return finalizeDecision(event, Decision.NEVER,
                    "Event expired at " + event.getExpiresAt(),
                    0.0, fallbackUsed, startTime, "EXPIRED");
        }
        explanation.append("Expiration: passed. ");

        // --- Step 2: Exact Duplicate Detection ---
        if (duplicateDetectionService.isExactDuplicate(event.getDedupeKey(), contentHash)) {
            return finalizeDecision(event, Decision.NEVER,
                    "Exact duplicate detected (dedupe_key or content hash match)",
                    0.0, fallbackUsed, startTime, "EXACT_DUPLICATE");
        }
        explanation.append("Exact duplicate: not found. ");

        // --- Step 3: Near-Duplicate Detection (via Python service) ---
        double nearDupScore = duplicateDetectionService.checkNearDuplicate(
                event.getUserId(), event.getMessage());
        if (nearDupScore >= 0) {
            return finalizeDecision(event, Decision.NEVER,
                    String.format("Near-duplicate detected (similarity=%.2f)", nearDupScore),
                    0.0, fallbackUsed, startTime, "NEAR_DUPLICATE");
        }
        explanation.append("Near-duplicate: not found. ");

        // --- Step 4: Priority Scoring (ML or Fallback) ---
        Double mlScore = pythonAIClient.getScore(
                event.getEventType(), event.getMessage(),
                event.getSource(), event.getChannel());

        double priorityScore;
        if (mlScore != null) {
            priorityScore = mlScore;
            explanation.append(String.format("ML score: %.2f. ", mlScore));
        } else {
            // Fallback scoring when Python service is unavailable
            fallbackUsed = true;
            priorityScore = fallbackScoringService.computeFallbackScore(
                    event.getEventType(), event.getMessage(),
                    event.getPriorityHint(), event.getChannel());
            explanation.append(String.format("Fallback score: %.2f (AI service unavailable). ", priorityScore));
        }

        // --- Step 5: Rules Engine Evaluation ---
        RulesEngine.RuleResult ruleResult = rulesEngine.evaluate(
                event.getEventType(), event.getChannel(),
                event.getSource(), event.getPriorityHint(), priorityScore);

        // Apply score adjustment from rules
        priorityScore = Math.max(0.0, Math.min(1.0,
                priorityScore + ruleResult.scoreAdjustment()));

        // Check for hard decision override from rules
        if (ruleResult.decisionOverride() != null) {
            explanation.append("Rule override: ").append(ruleResult.explanation()).append(". ");
            return finalizeDecision(event, ruleResult.decisionOverride(),
                    explanation.toString(), priorityScore, fallbackUsed, startTime,
                    ruleResult.decisionOverride() == Decision.NEVER ? "RULE" : null);
        }

        if (ruleResult.scoreAdjustment() != 0) {
            explanation.append(String.format("Rule adjustment: %+.2f. ", ruleResult.scoreAdjustment()));
        }

        // --- Step 6: Combine priority_hint with score ---
        priorityScore = applyPriorityHint(priorityScore, event.getPriorityHint());

        // --- Step 7: Alert Fatigue Check ---
        AlertFatigueService.FatigueResult fatigueResult = alertFatigueService.checkFatigue(
                event.getUserId(), event.getChannel(),
                event.getEventType(), priorityScore);

        if (fatigueResult.suppressed()) {
            explanation.append("Fatigue: ").append(fatigueResult.reason()).append(". ");
            // High priority fatigued events get deferred, low priority get suppressed
            if (priorityScore >= LATER_THRESHOLD) {
                return finalizeDecision(event, Decision.LATER,
                        explanation.toString(), priorityScore, fallbackUsed, startTime, null);
            } else {
                return finalizeDecision(event, Decision.NEVER,
                        explanation.toString(), priorityScore, fallbackUsed, startTime, "FATIGUE");
            }
        }
        explanation.append("Fatigue: passed. ");

        // --- Step 8: Final Decision Based on Priority Score ---
        Decision decision;
        if (priorityScore >= NOW_THRESHOLD) {
            decision = Decision.NOW;
            explanation.append(String.format("Final score %.2f >= %.2f → NOW", priorityScore, NOW_THRESHOLD));
        } else if (priorityScore >= LATER_THRESHOLD) {
            decision = Decision.LATER;
            explanation.append(String.format("Final score %.2f in [%.2f, %.2f) → LATER",
                    priorityScore, LATER_THRESHOLD, NOW_THRESHOLD));
        } else {
            decision = Decision.NEVER;
            explanation.append(String.format("Final score %.2f < %.2f → NEVER", priorityScore, LATER_THRESHOLD));
        }

        return finalizeDecision(event, decision, explanation.toString(),
                priorityScore, fallbackUsed, startTime,
                decision == Decision.NEVER ? "LOW_PRIORITY" : null);
    }

    /**
     * Get the decision for a previously processed event.
     */
    public DecisionResponse getDecision(String eventId) {
        if (eventId == null) return null;
        return eventRepository.findById(eventId)
                .map(event -> new DecisionResponse(
                        String.valueOf(event.getEventId()),
                        event.getDecision() != null ? event.getDecision().name() : "PENDING",
                        event.getExplanation() != null ? event.getExplanation() : "",
                        event.getPriorityScore(),
                        false, null))
                .orElse(null);
    }

    // --- Private Helpers ---

    /**
     * Finalize the decision: persist event, record suppression/defer, log audit.
     */
    private DecisionResponse finalizeDecision(Event event, Decision decision,
                                               String explanation, double priorityScore,
                                               boolean fallbackUsed, long startTime,
                                               String suppressionReason) {
        long processingTime = System.currentTimeMillis() - startTime;

        // Update event entity
        event.setDecision(decision);
        event.setExplanation(explanation);
        event.setPriorityScore(priorityScore);
        eventRepository.save(event);

        // Record suppression if NEVER
        if (decision == Decision.NEVER && suppressionReason != null) {
            SuppressionRecord suppression = new SuppressionRecord();
            suppression.setEventId(event.getEventId());
            suppression.setUserId(event.getUserId());
            suppression.setReason(suppressionReason);
            suppression.setDetails(explanation);
            suppressionRecordRepository.save(suppression);
        }

        // Schedule defer if LATER
        if (decision == Decision.LATER) {
            deferSchedulerService.scheduleDefer(
                    event.getEventId(), event.getUserId(), DEFER_DELAY_SECONDS);
        }

        // Record notification sent for fatigue tracking
        if (decision == Decision.NOW) {
            alertFatigueService.recordNotification(event.getUserId(), event.getChannel());
        }

        // Audit log
        auditService.logDecision(event.getEventId(), decision, explanation,
                fallbackUsed, priorityScore, processingTime);

        log.info("Event={} → {} (score={}, {}ms, fallback={})",
                event.getEventId(), decision, priorityScore, processingTime, fallbackUsed);

        return new DecisionResponse(
                event.getEventId(),
                decision.name(),
                explanation,
                priorityScore,
                fallbackUsed,
                processingTime);
    }

    /**
     * Build an Event entity from the request DTO.
     */
    private Event buildEvent(EventRequest request) {
        Event event = new Event();
        event.setEventId(request.getEventId());
        event.setUserId(request.getUserId());
        event.setEventType(request.getEventType());
        event.setMessage(request.getMessage());
        event.setSource(request.getSource());
        event.setPriorityHint(request.getPriorityHint());
        event.setTimestamp(Instant.parse(request.getTimestamp()));
        event.setChannel(request.getChannel());
        event.setDedupeKey(request.getDedupeKey());
        event.setMetadata(request.getMetadata());

        if (request.getExpiresAt() != null && !request.getExpiresAt().isBlank()) {
            event.setExpiresAt(Instant.parse(request.getExpiresAt()));
        }

        return event;
    }

    /**
     * Apply the optional priority_hint to adjust the score.
     */
    private double applyPriorityHint(double score, String priorityHint) {
        if (priorityHint == null) return score;

        double adjustment = switch (priorityHint.toUpperCase()) {
            case "CRITICAL" -> 0.3;
            case "HIGH"     -> 0.15;
            case "MEDIUM"   -> 0.0;
            case "LOW"      -> -0.1;
            default         -> 0.0;
        };

        return Math.max(0.0, Math.min(1.0, score + adjustment));
    }
}
