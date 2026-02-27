package com.notification.engine.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Objects;

/**
 * Application-wide configuration.
 * Sets up WebClient for communicating with the Python AI service,
 * and exposes fatigue/duplicate settings as injectable beans.
 */
@Configuration
public class AppConfig {

    @Value("${ai-service.base-url}")
    private String aiServiceBaseUrl;

    @Value("${ai-service.timeout-ms}")
    private int aiServiceTimeout;

    /**
     * WebClient configured to call the Python FastAPI AI/ML service.
     */
    @Bean
    public WebClient aiServiceWebClient() {
        return WebClient.builder()
                .baseUrl(Objects.requireNonNull(aiServiceBaseUrl, "ai-service.base-url must be configured"))
                .build();
    }
}
