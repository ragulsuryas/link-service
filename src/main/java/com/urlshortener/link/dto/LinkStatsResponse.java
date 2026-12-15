package com.urlshortener.link.dto;

import java.time.Instant;
import java.util.List;

// Click numbers for one link, as returned by analytics-service. The shape is a contract between the two services.
public record LinkStatsResponse(long totalClicks, List<HourCount> clicksPerHour, List<ReferrerCount> topReferrers) {

    // Clicks in one hour. hour is the start of that hour, in UTC.
    public record HourCount(Instant hour, long clicks) {
    }

    public record ReferrerCount(String referrer, long clicks) {
    }
}
