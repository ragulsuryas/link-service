package com.urlshortener.link.constant;

import java.util.Set;

public final class UrlConstants {

    public static final int MAX_URL_LENGTH = 2048;

    public static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");

    private UrlConstants() {
    }
}
