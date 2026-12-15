package com.urlshortener.link.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Duration;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class JwtConfigTest {

    JwtConfig config = new JwtConfig();

    @Test
    void readsTheSigningKeyFromPemAndWorksOutThePublicKey() throws Exception {
        KeyPair original = KeyPairGenerator.getInstance("RSA").generateKeyPair();
        String pem = "-----BEGIN PRIVATE KEY-----\n"
                + Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(original.getPrivate().getEncoded())
                + "\n-----END PRIVATE KEY-----\n";

        KeyPair loaded = config.jwtKeyPair(new JwtProperties(Duration.ofHours(1), pem));

        assertThat(loaded.getPublic().getEncoded()).isEqualTo(original.getPublic().getEncoded());
    }

    @Test
    void theSameKeyGivesTheSameKeyEveryStartup() throws Exception {
        KeyPair original = KeyPairGenerator.getInstance("RSA").generateKeyPair();
        String pem = "-----BEGIN PRIVATE KEY-----"
                + Base64.getEncoder().encodeToString(original.getPrivate().getEncoded())
                + "-----END PRIVATE KEY-----";
        JwtProperties properties = new JwtProperties(Duration.ofHours(1), pem);

        KeyPair first = config.jwtKeyPair(properties);
        KeyPair second = config.jwtKeyPair(properties);

        assertThat(first.getPublic()).isEqualTo(second.getPublic());
    }

    @Test
    void makesATemporaryKeyWhenNoneIsConfigured() throws Exception {
        KeyPair first = config.jwtKeyPair(new JwtProperties(Duration.ofHours(1), ""));
        KeyPair second = config.jwtKeyPair(new JwtProperties(Duration.ofHours(1), null));

        assertThat(first.getPublic()).isNotEqualTo(second.getPublic());
    }
}
