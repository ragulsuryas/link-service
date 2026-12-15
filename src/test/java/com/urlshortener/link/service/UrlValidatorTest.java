package com.urlshortener.link.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.urlshortener.link.exception.InvalidUrlException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class UrlValidatorTest {

    private final UrlValidator validator = new UrlValidator();

    @ParameterizedTest
    @ValueSource(strings = {
            "https://example.com",
            "http://example.com",
            "HTTPS://Example.com/Path",
            "https://example.com:8080/a/b?x=1&y=2#top",
            "https://sub.example.co.in/page",
            "http://8.8.8.8/dns"
    })
    void acceptsNormalUrls(String url) {
        assertThatCode(() -> validator.validate(url)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void rejectsEmptyUrls(String url) {
        assertThatThrownBy(() -> validator.validate(url)).isInstanceOf(InvalidUrlException.class);
    }

    @Test
    void rejectsUrlsThatAreTooLong() {
        String url = "https://example.com/" + "a".repeat(2048);

        assertThatThrownBy(() -> validator.validate(url)).isInstanceOf(InvalidUrlException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "example.com",
            "ftp://example.com/file",
            "javascript:alert(1)",
            "file:///etc/passwd",
            "http://",
            "https:///path",
            "https://exa mple.com"
    })
    void rejectsBrokenOrUnsupportedUrls(String url) {
        assertThatThrownBy(() -> validator.validate(url)).isInstanceOf(InvalidUrlException.class);
    }

    @Test
    void rejectsCredentialsInTheUrl() {
        assertThatThrownBy(() -> validator.validate("https://user:secret@example.com"))
                .isInstanceOf(InvalidUrlException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://localhost:8080",
            "http://app.localhost",
            "http://127.0.0.1",
            "http://0.0.0.0",
            "http://10.0.0.5",
            "http://172.16.0.1",
            "http://192.168.1.1",
            "http://169.254.169.254/latest/meta-data",
            "http://[::1]/",
            "http://999.1.1.1"
    })
    void rejectsLocalAndInternalAddresses(String url) {
        assertThatThrownBy(() -> validator.validate(url)).isInstanceOf(InvalidUrlException.class);
    }
}
