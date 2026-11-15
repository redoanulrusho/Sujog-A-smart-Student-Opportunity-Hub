package com.sujog.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "sujog")
public record AppProperties(
        String zone,
        Jwt jwt,
        Cors cors,
        Seed seed,
        Ocr ocr,
        Github github,
        Match match,
        Reminders reminders) {

    public record Jwt(String secret, int expiryHours) {
    }

    public record Cors(List<String> allowedOrigins) {
    }

    public record Seed(boolean enabled, String adminPassword) {
    }

    public record Ocr(String tesseractPath, String languages, int timeoutSeconds) {
    }

    public record Github(String baseUrl, String token) {
    }

    public record Match(int notifyThreshold) {
    }

    public record Reminders(List<Integer> days) {
    }
}
