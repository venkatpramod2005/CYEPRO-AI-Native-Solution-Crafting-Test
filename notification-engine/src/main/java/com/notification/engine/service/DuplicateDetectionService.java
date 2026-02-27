package com.notification.engine.service;

import com.notification.engine.model.Event;
import com.notification.engine.repository.EventRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * Service for detecting duplicate notifications.
 *
 * Two strategies:
 * 1. Exact duplicate: via dedupe_key or content hash (SHA-256 of message+source)
 * 2. Near duplicate: via Python AI similarity service (cosine/heuristic)
 */
@Service
public class DuplicateDetectionService {

    private static final Logger log = LoggerFactory.getLogger(DuplicateDetectionService.class);

    private final EventRepository eventRepository;
    private final PythonAIClient pythonAIClient;
    private final double similarityThreshold;

    public DuplicateDetectionService(EventRepository eventRepository,
                                     PythonAIClient pythonAIClient,
                                     @Value("${duplicate.similarity-threshold}") double similarityThreshold) {
        this.eventRepository = eventRepository;
        this.pythonAIClient = pythonAIClient;
        this.similarityThreshold = similarityThreshold;
    }

    /**
     * Check if an event is an exact duplicate.
     * First checks dedupe_key, then falls back to content hash comparison.
     *
     * @return true if exact duplicate found
     */
    public boolean isExactDuplicate(String dedupeKey, String contentHash) {
        // Strategy 1: Check by explicit dedupe key
        if (dedupeKey != null && !dedupeKey.isBlank()) {
            Optional<Event> existing = eventRepository.findByDedupeKey(dedupeKey);
            if (existing.isPresent()) {
                log.info("Exact duplicate detected via dedupe_key={}", dedupeKey);
                return true;
            }
        }

        // Strategy 2: Check by content hash
        if (contentHash != null) {
            Optional<Event> existing = eventRepository.findByContentHash(contentHash);
            if (existing.isPresent()) {
                log.info("Exact duplicate detected via content_hash={}", contentHash);
                return true;
            }
        }

        return false;
    }

    /**
     * Check if the incoming message is a near-duplicate of any recent message
     * from the same user by calling the Python similarity service.
     *
     * @return similarity score if near-duplicate detected (>= threshold), -1.0 otherwise
     */
    public double checkNearDuplicate(String userId, String message) {
        List<Event> recentEvents = eventRepository.findTop10ByUserIdOrderByTimestampDesc(userId);

        for (Event recent : recentEvents) {
            Double similarity = pythonAIClient.getSimilarity(message, recent.getMessage());
            if (similarity != null && similarity >= similarityThreshold) {
                log.info("Near-duplicate detected: similarity={} (threshold={})",
                        similarity, similarityThreshold);
                return similarity;
            }
        }

        return -1.0;
    }

    /**
     * Generate a SHA-256 content hash from message and source
     * for hash-based exact duplicate detection.
     */
    public String generateContentHash(String message, String source) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String combined = message + "|" + source;
            byte[] hash = digest.digest(combined.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            log.error("SHA-256 not available", e);
            return null;
        }
    }
}
