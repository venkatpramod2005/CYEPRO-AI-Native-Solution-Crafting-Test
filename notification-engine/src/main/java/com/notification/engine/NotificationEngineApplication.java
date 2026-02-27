package com.notification.engine;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Main entry point for the Notification Prioritization Engine.
 * Enables scheduling for deferred notification re-evaluation.
 */
@SpringBootApplication
@EnableScheduling
public class NotificationEngineApplication {

    public static void main(String[] args) {
        SpringApplication.run(NotificationEngineApplication.class, args);
    }
}
