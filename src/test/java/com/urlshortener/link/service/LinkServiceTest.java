package com.urlshortener.link.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.urlshortener.link.config.LinkProperties;
import com.urlshortener.link.dto.CreateLinkRequest;
import com.urlshortener.link.dto.LinkResponse;
import com.urlshortener.link.exception.InvalidExpiryException;
import com.urlshortener.link.exception.InvalidUrlException;
import com.urlshortener.link.model.Link;
import com.urlshortener.link.repository.LinkRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class LinkServiceTest {

    private static final long OWNER_ID = 7L;

    @Mock
    UrlValidator urlValidator;

    @Mock
    IdGenerator idGenerator;

    @Mock
    LinkRepository linkRepository;

    @Mock
    AnalyticsClient analyticsClient;

    LinkService linkService;

    @BeforeEach
    void setUp() {
        LinkProperties properties = new LinkProperties("https://sho.rt", Duration.ofDays(30));
        linkService = new LinkService(urlValidator, idGenerator, linkRepository, properties, analyticsClient, new CodeShuffler("test-key"), new io.micrometer.core.instrument.simple.SimpleMeterRegistry());
    }

    @Test
    void createsAShortLink() {
        when(idGenerator.nextId()).thenReturn(62L);

        LinkResponse response = linkService.create(new CreateLinkRequest("https://example.com/page", null), OWNER_ID);

        assertThat(response.code()).isEqualTo(Base62.encode(new CodeShuffler("test-key").shuffle(62)));   // id 62, scrambled
        assertThat(response.shortUrl()).isEqualTo("https://sho.rt/" + response.code());
        assertThat(response.longUrl()).isEqualTo("https://example.com/page");
        assertThat(response.createdAt()).isNotNull();
        assertThat(response.expiresAt()).isNull();
    }

    @Test
    void savesTheLinkWithTheGeneratedIdAndTheOwner() {
        when(idGenerator.nextId()).thenReturn(125L);
        Instant expiresAt = Instant.now().plus(1, ChronoUnit.DAYS);

        linkService.create(new CreateLinkRequest("https://example.com", expiresAt), OWNER_ID);

        ArgumentCaptor<Link> saved = ArgumentCaptor.forClass(Link.class);
        verify(linkRepository).save(saved.capture());
        assertThat(saved.getValue().getId()).isEqualTo(125L);
        assertThat(saved.getValue().getLongUrl()).isEqualTo("https://example.com");
        assertThat(saved.getValue().getExpiresAt()).isEqualTo(expiresAt);
        assertThat(saved.getValue().getOwnerId()).isEqualTo(OWNER_ID);
    }

    @Test
    void aLinkWithoutALoginExpiresAfter30DaysByDefault() {
        when(idGenerator.nextId()).thenReturn(1L);

        LinkResponse response = linkService.create(new CreateLinkRequest("https://example.com", null), null);

        assertThat(response.expiresAt()).isBetween(
                Instant.now().plus(30, ChronoUnit.DAYS).minusSeconds(5),
                Instant.now().plus(30, ChronoUnit.DAYS).plusSeconds(5));
    }

    @Test
    void aLinkWithoutALoginHasNoOwner() {
        when(idGenerator.nextId()).thenReturn(1L);

        linkService.create(new CreateLinkRequest("https://example.com", null), null);

        ArgumentCaptor<Link> saved = ArgumentCaptor.forClass(Link.class);
        verify(linkRepository).save(saved.capture());
        assertThat(saved.getValue().getOwnerId()).isNull();
    }

    @Test
    void aLinkWithoutALoginCannotExpireLaterThan30Days() {
        when(idGenerator.nextId()).thenReturn(1L);
        Instant inAYear = Instant.now().plus(365, ChronoUnit.DAYS);

        LinkResponse response = linkService.create(new CreateLinkRequest("https://example.com", inAYear), null);

        assertThat(response.expiresAt()).isBefore(Instant.now().plus(31, ChronoUnit.DAYS));
    }

    @Test
    void aLinkWithoutALoginKeepsAShorterExpiry() {
        when(idGenerator.nextId()).thenReturn(1L);
        Instant inTwoDays = Instant.now().plus(2, ChronoUnit.DAYS);

        LinkResponse response = linkService.create(new CreateLinkRequest("https://example.com", inTwoDays), null);

        assertThat(response.expiresAt()).isEqualTo(inTwoDays);
    }

    @Test
    void aLoggedInUserCanAskForALinkThatNeverExpires() {
        when(idGenerator.nextId()).thenReturn(1L);

        LinkResponse response = linkService.create(new CreateLinkRequest("https://example.com", null), OWNER_ID);

        assertThat(response.expiresAt()).isNull();
    }

    @Test
    void aLoggedInUserCanAskForALongExpiry() {
        when(idGenerator.nextId()).thenReturn(1L);
        Instant inAYear = Instant.now().plus(365, ChronoUnit.DAYS);

        LinkResponse response = linkService.create(new CreateLinkRequest("https://example.com", inAYear), OWNER_ID);

        assertThat(response.expiresAt()).isEqualTo(inAYear);
    }

    @Test
    void doesNotSaveWhenTheUrlIsInvalid() {
        doThrow(new InvalidUrlException("bad url")).when(urlValidator).validate("ftp://example.com");

        assertThatThrownBy(() -> linkService.create(new CreateLinkRequest("ftp://example.com", null), OWNER_ID))
                .isInstanceOf(InvalidUrlException.class);

        verify(linkRepository, never()).save(any());
        verifyNoInteractions(idGenerator);
    }

    @Test
    void rejectsAnExpiryInThePast() {
        Instant yesterday = Instant.now().minus(1, ChronoUnit.DAYS);

        assertThatThrownBy(() -> linkService.create(new CreateLinkRequest("https://example.com", yesterday), OWNER_ID))
                .isInstanceOf(InvalidExpiryException.class);

        verify(linkRepository, never()).save(any());
        verifyNoInteractions(idGenerator);
    }
}
