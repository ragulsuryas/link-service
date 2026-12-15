package com.urlshortener.link.dto;

import static com.urlshortener.link.constant.UrlConstants.MAX_URL_LENGTH;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record CreateLinkRequest(

        @NotBlank(message = "longUrl is required")
        @Size(max = MAX_URL_LENGTH, message = "longUrl must not be longer than 2048 characters")
        String longUrl,

        Instant expiresAt
) {
}
