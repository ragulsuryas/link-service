package com.urlshortener.link.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

// Settings from application.yml under "app.jwt".
// privateKey is the RSA signing key in PEM format. When empty, a temporary key is made at startup (local use only).
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(Duration ttl, String privateKey) {
}
