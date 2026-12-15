package com.urlshortener.link.constant;

// How link-service talks to analytics-service. The header name must match analytics-service.
public final class AnalyticsConstants {

    public static final String INTERNAL_KEY_HEADER = "X-Internal-Key";

    public static final String STATS_PATH = "/api/v1/stats/{code}";

    private AnalyticsConstants() {
    }
}
