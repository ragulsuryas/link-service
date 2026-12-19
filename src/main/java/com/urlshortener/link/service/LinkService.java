package com.urlshortener.link.service;

import com.urlshortener.link.config.LinkProperties;
import com.urlshortener.link.dto.CreateLinkRequest;
import com.urlshortener.link.constant.PageConstants;
import com.urlshortener.link.dto.LinkPageResponse;
import com.urlshortener.link.dto.LinkStatsResponse;
import com.urlshortener.link.dto.LinkResponse;
import com.urlshortener.link.exception.InvalidExpiryException;
import com.urlshortener.link.exception.LinkNotFoundException;
import com.urlshortener.link.model.Link;
import com.urlshortener.link.repository.LinkRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

@Service
public class LinkService {

    private final UrlValidator urlValidator;
    private final IdGenerator idGenerator;
    private final LinkRepository linkRepository;
    private final LinkProperties properties;
    private final AnalyticsClient analyticsClient;
    private final CodeShuffler codeShuffler;
    private final MeterRegistry meterRegistry;

    public LinkService(UrlValidator urlValidator,
                       IdGenerator idGenerator,
                       LinkRepository linkRepository,
                       LinkProperties properties,
                       AnalyticsClient analyticsClient,
                       CodeShuffler codeShuffler,
                       MeterRegistry meterRegistry) {
        this.urlValidator = urlValidator;
        this.idGenerator = idGenerator;
        this.linkRepository = linkRepository;
        this.properties = properties;
        this.analyticsClient = analyticsClient;
        this.codeShuffler = codeShuffler;
        this.meterRegistry = meterRegistry;
    }

    // Creates a short link for the given long URL. ownerId is empty when the caller is not logged in.
    public LinkResponse create(CreateLinkRequest request, Long ownerId) {
        urlValidator.validate(request.longUrl());
        checkExpiryIsInTheFuture(request.expiresAt());
        Instant expiresAt = chooseExpiry(request.expiresAt(), ownerId);

        long id = idGenerator.nextId();
        Link link = new Link(id, request.longUrl(), Instant.now(), expiresAt, ownerId);
        linkRepository.save(link);
        meterRegistry.counter("links.shortened", "owner", ownerId == null ? "anonymous" : "user").increment();

        return toResponse(link);
    }

    // One page of the user's own links, newest first. Page numbers start at 0.
    public LinkPageResponse list(long ownerId, int page, int size) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), PageConstants.MAX_PAGE_SIZE);
        PageRequest request = PageRequest.of(safePage, safeSize, Sort.by("createdAt").descending());

        Page<Link> links = linkRepository.findByOwnerId(ownerId, request);
        return new LinkPageResponse(
                links.map(this::toResponse).getContent(), safePage, safeSize, links.getTotalElements());
    }

    // Deletes one of the user's own links. Someone else's link looks the same as one that does not exist.
    // Redirect-service may keep serving a deleted link from its cache for a few minutes.
    public void delete(long ownerId, String code) {
        Link link = linkRepository.findByIdAndOwnerId(decodeOrNotFound(code), ownerId)
                .orElseThrow(() -> new LinkNotFoundException("Link not found"));
        linkRepository.delete(link);
    }

    // Click numbers for one of the user's own links. Someone else's link looks the same as one that does not exist.
    public LinkStatsResponse stats(long ownerId, String code) {
        linkRepository.findByIdAndOwnerId(decodeOrNotFound(code), ownerId)
                .orElseThrow(() -> new LinkNotFoundException("Link not found"));
        return analyticsClient.fetchStats(code);
    }

    // A code that is not valid Base62 can never exist, so it is simply "not found"
    private long decodeOrNotFound(String code) {
        try {
            return codeShuffler.unshuffle(Base62.decode(code));
        } catch (IllegalArgumentException e) {
            throw new LinkNotFoundException("Link not found");
        }
    }

    private void checkExpiryIsInTheFuture(Instant expiresAt) {
        if (expiresAt != null && !expiresAt.isAfter(Instant.now())) {
            throw new InvalidExpiryException("expiresAt must be in the future");
        }
    }

    // Logged-in users get what they asked for. Links created without logging in always expire,
    // within the configured limit (30 days by default).
    private Instant chooseExpiry(Instant requested, Long ownerId) {
        if (ownerId != null) {
            return requested;
        }
        Instant latestAllowed = Instant.now().plus(properties.anonymousLinkTtl());
        if (requested == null || requested.isAfter(latestAllowed)) {
            return latestAllowed;
        }
        return requested;
    }

    private LinkResponse toResponse(Link link) {
        String code = Base62.encode(codeShuffler.shuffle(link.getId()));
        String shortUrl = properties.baseUrl() + "/" + code;
        return new LinkResponse(code, shortUrl, link.getLongUrl(), link.getCreatedAt(), link.getExpiresAt());
    }
}
