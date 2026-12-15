package com.urlshortener.link.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ClientIpResolverTest {

    @Test
    void usesTheConnectionAddressWhenNoHeaderIsConfigured() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.5");
        request.addHeader("CF-Connecting-IP", "198.51.100.9");   // ignored: nobody told us to trust it

        assertThat(new ClientIpResolver("").resolve(request)).isEqualTo("203.0.113.5");
    }

    @Test
    void usesTheConfiguredHeaderWhenItIsPresent() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");   // the proxy
        request.addHeader("CF-Connecting-IP", " 198.51.100.9 ");

        assertThat(new ClientIpResolver("CF-Connecting-IP").resolve(request)).isEqualTo("198.51.100.9");
    }

    @Test
    void fallsBackToTheConnectionAddressWhenTheHeaderIsMissing() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.5");

        assertThat(new ClientIpResolver("CF-Connecting-IP").resolve(request)).isEqualTo("203.0.113.5");
    }

    @Test
    void localIpv4AndIpv6AreTheSameClient() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("0:0:0:0:0:0:0:1");

        assertThat(new ClientIpResolver("").resolve(request)).isEqualTo("127.0.0.1");
    }

    @Test
    void usesTheLastEntryOfAForwardedForList() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "6.6.6.6, 198.51.100.9");   // first is faked by the client, last added by the proxy

        assertThat(new ClientIpResolver("X-Forwarded-For").resolve(request)).isEqualTo("198.51.100.9");
    }
}
