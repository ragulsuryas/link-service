package com.urlshortener.link.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

// Settings from application.yml under "app.jwt"
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(Duration ttl) {
}
