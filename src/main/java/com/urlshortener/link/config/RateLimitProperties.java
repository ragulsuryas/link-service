package com.urlshortener.link.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

// Settings from application.yml under "app.rate-limit"
@ConfigurationProperties(prefix = "app.rate-limit")
public record RateLimitProperties(boolean enabled, Rule anonymousCreate, Rule userCreate, Rule auth) {

    // "capacity" requests allowed, refilled evenly over "period". For example 10 per hour.
    public record Rule(int capacity, Duration period) {
    }
}
