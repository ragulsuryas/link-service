package com.urlshortener.link.exception;

// The link does not exist, or belongs to someone else. Both look the same to the caller.
public class LinkNotFoundException extends RuntimeException {

    public LinkNotFoundException(String message) {
        super(message);
    }
}
