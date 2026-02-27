package com.notification.engine.controller;

import com.notification.engine.dto.DecisionResponse;
import com.notification.engine.dto.EventRequest;
import com.notification.engine.service.DecisionEngine;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST controller for event ingestion and decision retrieval.
 *
 * Endpoints:
 *   POST /events           → ingest a notification event, return decision
 *   GET  /decision/{id}    → retrieve decision for a previously processed event
 */
@RestController
public class EventController {

    private static final Logger log = LoggerFactory.getLogger(EventController.class);
    private final DecisionEngine decisionEngine;

    public EventController(DecisionEngine decisionEngine) {
        this.decisionEngine = decisionEngine;
    }

    /**
     * Ingest a notification event and return the prioritization decision.
     *
     * Decision will be one of:
     *   NOW   → send immediately
     *   LATER → defer/schedule
     *   NEVER → suppress
     */
    @PostMapping("/events")
    public ResponseEntity<DecisionResponse> ingestEvent(@Valid @RequestBody EventRequest request) {
        log.info("Ingesting event: id={} type={} user={} channel={}",
                request.getEventId(), request.getEventType(),
                request.getUserId(), request.getChannel());

        try {
            DecisionResponse response = decisionEngine.processEvent(request);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            log.error("Error processing event {}: {}", request.getEventId(), e.getMessage(), e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(new DecisionResponse(
                            request.getEventId(), "ERROR",
                            "Internal error: " + e.getMessage(),
                            null, false, null));
        }
    }

    /**
     * Retrieve the decision for a previously processed event.
     */
    @GetMapping("/decision/{eventId}")
    public ResponseEntity<?> getDecision(@PathVariable String eventId) {
        DecisionResponse response = decisionEngine.getDecision(eventId);
        if (response == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "Event not found: " + eventId));
        }
        return ResponseEntity.ok(response);
    }
}
