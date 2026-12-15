package com.urlshortener.link.dto;

import java.util.List;

// One page of links, with the numbers a client needs to show page buttons
public record LinkPageResponse(
        List<LinkResponse> items,
        int page,
        int size,
        long totalItems
) {
}
