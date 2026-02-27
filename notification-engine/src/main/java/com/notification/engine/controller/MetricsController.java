package com.notification.engine.controller;

import com.notification.engine.dto.MetricsResponse;
import com.notification.engine.service.MetricsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for operational metrics.
 *
 * Endpoints:
 *   GET /metrics → return system-wide decision metrics
 */
@RestController
public class MetricsController {

    private final MetricsService metricsService;

    public MetricsController(MetricsService metricsService) {
        this.metricsService = metricsService;
    }

    /**
     * Return operational metrics for monitoring dashboards.
     * Includes decision latency, suppression rate, duplicate rate,
     * fallback rate, and notifications sent.
     */
    @GetMapping("/metrics")
    public ResponseEntity<MetricsResponse> getMetrics() {
        return ResponseEntity.ok(metricsService.getMetrics());
    }
}
