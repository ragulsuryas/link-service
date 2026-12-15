package com.urlshortener.link.exception;

// analytics-service could not be reached or gave an error. The link itself is fine.
public class StatsUnavailableException extends RuntimeException {

    public StatsUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
