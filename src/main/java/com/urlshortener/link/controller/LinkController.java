package com.urlshortener.link.controller;

import com.urlshortener.link.dto.CreateLinkRequest;
import com.urlshortener.link.dto.LinkResponse;
import com.urlshortener.link.service.LinkService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/links")
public class LinkController {

    private final LinkService linkService;

    public LinkController(LinkService linkService) {
        this.linkService = linkService;
    }

    // Creates a short link and returns 201 with the short URL in the Location header.
    // Logging in is optional: without a token the link has no owner and expires within 30 days.
    @PostMapping
    public ResponseEntity<LinkResponse> create(@AuthenticationPrincipal Jwt token,
                                               @Valid @RequestBody CreateLinkRequest request) {
        Long ownerId = token == null ? null : Long.valueOf(token.getSubject());   // the subject is the user id
        LinkResponse response = linkService.create(request, ownerId);
        return ResponseEntity.created(URI.create(response.shortUrl())).body(response);
    }
}
