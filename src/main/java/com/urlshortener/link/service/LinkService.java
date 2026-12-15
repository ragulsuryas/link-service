package com.urlshortener.link.service;

import com.urlshortener.link.config.LinkProperties;
import com.urlshortener.link.dto.CreateLinkRequest;
import com.urlshortener.link.dto.LinkResponse;
import com.urlshortener.link.exception.InvalidExpiryException;
import com.urlshortener.link.model.Link;
import com.urlshortener.link.repository.LinkRepository;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class LinkService {

    private final UrlValidator urlValidator;
    private final IdGenerator idGenerator;
    private final LinkRepository linkRepository;
    private final LinkProperties properties;

    public LinkService(UrlValidator urlValidator,
                       IdGenerator idGenerator,
                       LinkRepository linkRepository,
                       LinkProperties properties) {
        this.urlValidator = urlValidator;
        this.idGenerator = idGenerator;
        this.linkRepository = linkRepository;
        this.properties = properties;
    }

    // Creates a short link for the given long URL. ownerId is empty when the caller is not logged in.
    public LinkResponse create(CreateLinkRequest request, Long ownerId) {
        urlValidator.validate(request.longUrl());
        checkExpiryIsInTheFuture(request.expiresAt());
        Instant expiresAt = chooseExpiry(request.expiresAt(), ownerId);

        long id = idGenerator.nextId();
        Link link = new Link(id, request.longUrl(), Instant.now(), expiresAt, ownerId);
        linkRepository.save(link);

        return toResponse(link);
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
        String code = Base62.encode(link.getId());
        String shortUrl = properties.baseUrl() + "/" + code;
        return new LinkResponse(code, shortUrl, link.getLongUrl(), link.getCreatedAt(), link.getExpiresAt());
    }
}
