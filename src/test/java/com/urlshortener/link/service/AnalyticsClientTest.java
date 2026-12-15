package com.urlshortener.link.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.urlshortener.link.dto.LinkStatsResponse;
import com.urlshortener.link.exception.StatsUnavailableException;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class AnalyticsClientTest {

    MockRestServiceServer server;
    AnalyticsClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://analytics.test");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new AnalyticsClient(builder.build(), "secret-key");
    }

    @Test
    void asksForTheCodeWithTheInternalKeyAndReadsTheNumbers() {
        server.expect(requestTo("http://analytics.test/api/v1/stats/abc"))
                .andExpect(header("X-Internal-Key", "secret-key"))
                .andRespond(withSuccess("""
                        {"totalClicks":5,
                         "clicksPerHour":[{"hour":"2026-12-15T14:00:00Z","clicks":5}],
                         "topReferrers":[{"referrer":"Direct","clicks":5}]}
                        """, MediaType.APPLICATION_JSON));

        LinkStatsResponse stats = client.fetchStats("abc");

        assertThat(stats.totalClicks()).isEqualTo(5);
        assertThat(stats.clicksPerHour()).hasSize(1);
        assertThat(stats.clicksPerHour().get(0).clicks()).isEqualTo(5);
        assertThat(stats.topReferrers().get(0).referrer()).isEqualTo("Direct");
        server.verify();
    }

    @Test
    void reportsStatsUnavailableWhenAnalyticsReturnsAnError() {
        server.expect(requestTo("http://analytics.test/api/v1/stats/abc")).andRespond(withServerError());

        assertThatThrownBy(() -> client.fetchStats("abc")).isInstanceOf(StatsUnavailableException.class);
    }

    @Test
    void reportsStatsUnavailableWhenAnalyticsCannotBeReached() {
        server.expect(requestTo("http://analytics.test/api/v1/stats/abc"))
                .andRespond(request -> {
                    throw new IOException("connection refused");
                });

        assertThatThrownBy(() -> client.fetchStats("abc")).isInstanceOf(StatsUnavailableException.class);
    }
}
