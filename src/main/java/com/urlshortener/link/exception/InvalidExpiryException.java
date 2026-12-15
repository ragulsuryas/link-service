package com.urlshortener.link.exception;

public class InvalidExpiryException extends RuntimeException {

    public InvalidExpiryException(String message) {
        super(message);
    }
}
