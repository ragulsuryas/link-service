package com.urlshortener.link.service;

import com.urlshortener.link.config.AnalyticsProperties;
import com.urlshortener.link.constant.AnalyticsConstants;
import com.urlshortener.link.dto.LinkStatsResponse;
import com.urlshortener.link.exception.StatsUnavailableException;
import java.net.http.HttpClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

// Asks analytics-service for the click numbers of a link
@Component
public class AnalyticsClient {

    private final RestClient restClient;
    private final String internalKey;

    @Autowired
    public AnalyticsClient(AnalyticsProperties properties) {
        this(buildRestClient(properties), properties.internalKey());
    }

    // Lets tests supply their own RestClient
    AnalyticsClient(RestClient restClient, String internalKey) {
        this.restClient = restClient;
        this.internalKey = internalKey;
    }

    // Throws StatsUnavailableException when analytics-service is down, slow, or returns an error
    public LinkStatsResponse fetchStats(String code) {
        try {
            return restClient.get()
                    .uri(AnalyticsConstants.STATS_PATH, code)
                    .header(AnalyticsConstants.INTERNAL_KEY_HEADER, internalKey)
                    .retrieve()
                    .body(LinkStatsResponse.class);
        } catch (RuntimeException e) {
            throw new StatsUnavailableException("Stats are not available right now", e);
        }
    }

    private static RestClient buildRestClient(AnalyticsProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.timeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.timeout());
        return RestClient.builder().baseUrl(properties.baseUrl()).requestFactory(requestFactory).build();
    }
}
