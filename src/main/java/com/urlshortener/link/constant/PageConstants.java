package com.urlshortener.link.constant;

public final class PageConstants {

    public static final int DEFAULT_PAGE_SIZE = 20;

    // A client cannot ask for more than this in one request
    public static final int MAX_PAGE_SIZE = 50;

    private PageConstants() {
    }
}
