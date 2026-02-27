package com.notification.engine.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.Map;

/**
 * Client for the Python FastAPI AI/ML service.
 * Provides priority scoring and similarity detection.
 * Includes timeout handling for fallback scenarios.
 */
@Service
public class PythonAIClient {

    private static final Logger log = LoggerFactory.getLogger(PythonAIClient.class);

    private final WebClient webClient;
    private final int timeoutMs;

    public PythonAIClient(WebClient aiServiceWebClient,
                          @Value("${ai-service.timeout-ms}") int timeoutMs) {
        this.webClient = aiServiceWebClient;
        this.timeoutMs = timeoutMs;
    }

    /**
     * Call the Python /score endpoint to get ML-based priority score.
     *
     * @param eventType  the type of notification event
     * @param message    the notification message
     * @param source     originating source system
     * @param channel    delivery channel
     * @return priority score between 0.0 and 1.0, or null if service unavailable
     */
    public Double getScore(String eventType, String message, String source, String channel) {
        try {
            Map<String, Object> body = Map.of(
                    "event_type", eventType,
                    "message", message,
                    "source", source,
                    "channel", channel
            );

            @SuppressWarnings({"unchecked", "null"})
            Map<String, Object> response = (Map<String, Object>) webClient.post()
                    .uri("/score")
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .timeout(Duration.ofMillis(timeoutMs))
                    .block();

            if (response != null && response.containsKey("priority_score")) {
                return ((Number) response.get("priority_score")).doubleValue();
            }
            return null;
        } catch (Exception e) {
            log.warn("Python AI service /score unavailable: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Call the Python /similarity endpoint to detect near-duplicate messages.
     *
     * @param message1 first message to compare
     * @param message2 second message to compare
     * @return similarity score between 0.0 and 1.0, or null if service unavailable
     */
    public Double getSimilarity(String message1, String message2) {
        try {
            Map<String, Object> body = Map.of(
                    "message1", message1,
                    "message2", message2
            );

            @SuppressWarnings({"unchecked", "null"})
            Map<String, Object> response = (Map<String, Object>) webClient.post()
                    .uri("/similarity")
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .timeout(Duration.ofMillis(timeoutMs))
                    .block();

            if (response != null && response.containsKey("similarity_score")) {
                return ((Number) response.get("similarity_score")).doubleValue();
            }
            return null;
        } catch (Exception e) {
            log.warn("Python AI service /similarity unavailable: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Check if the Python AI service is reachable.
     */
    public boolean isAvailable() {
        try {
            webClient.get()
                    .uri("/health")
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofMillis(timeoutMs))
                    .block();
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
