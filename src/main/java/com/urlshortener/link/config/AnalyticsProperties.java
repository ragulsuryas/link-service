package com.urlshortener.link.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

// Where analytics-service is, and the key that proves we are allowed to read its stats.
// timeout is kept short: a slow analytics-service must not make the stats page hang.
@ConfigurationProperties(prefix = "app.analytics")
public record AnalyticsProperties(String baseUrl, String internalKey, Duration timeout) {
}
