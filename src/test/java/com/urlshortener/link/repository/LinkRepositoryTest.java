package com.urlshortener.link.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.urlshortener.link.AbstractIntegrationTest;
import com.urlshortener.link.model.Link;
import com.urlshortener.link.service.IdGenerator;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class LinkRepositoryTest extends AbstractIntegrationTest {

    @Autowired
    LinkRepository linkRepository;

    @Autowired
    IdGenerator idGenerator;

    @Test
    void savesAndFindsALinkById() {
        long id = idGenerator.nextId();
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant expiresAt = now.plus(7, ChronoUnit.DAYS);

        linkRepository.save(new Link(id, "https://example.com/some/long/path", now, expiresAt, null));
        Link found = linkRepository.findById(id).orElseThrow();

        assertThat(found.getLongUrl()).isEqualTo("https://example.com/some/long/path");
        assertThat(found.getCreatedAt()).isEqualTo(now);
        assertThat(found.getExpiresAt()).isEqualTo(expiresAt);
    }

    @Test
    void linkWithoutExpiryNeverExpires() {
        long id = idGenerator.nextId();

        linkRepository.save(new Link(id, "https://example.com", Instant.now(), null, null));
        Link found = linkRepository.findById(id).orElseThrow();

        assertThat(found.getExpiresAt()).isNull();
    }
}
