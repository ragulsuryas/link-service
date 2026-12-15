package com.urlshortener.link.service;

public record RateLimitResult(boolean allowed, long retryAfterSeconds) {

    public static RateLimitResult permit() {
        return new RateLimitResult(true, 0);
    }
}
