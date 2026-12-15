package com.urlshortener.link.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

// Settings from application.yml under "app".
// baseUrl has no trailing slash, e.g. https://sho.rt
// anonymousLinkTtl is the longest an expiry can be for links created without logging in.
@ConfigurationProperties(prefix = "app")
public record LinkProperties(String baseUrl, Duration anonymousLinkTtl) {
}
