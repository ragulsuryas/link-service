package com.urlshortener.link.controller;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.urlshortener.link.AbstractIntegrationTest;
import com.urlshortener.link.TestAuth;
import com.urlshortener.link.dto.LinkStatsResponse;
import com.urlshortener.link.exception.StatsUnavailableException;
import com.urlshortener.link.service.AnalyticsClient;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

// Only the owner of a link can see its stats. analytics-service itself is replaced by a stand-in.
@AutoConfigureMockMvc
class LinkStatsTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    AnalyticsClient analyticsClient;

    String alice;
    String bob;
    String code;

    @BeforeEach
    void setUp() throws Exception {
        alice = TestAuth.registerAndLogin(mockMvc);
        bob = TestAuth.registerAndLogin(mockMvc);
        code = createLink(alice);
    }

    @Test
    void theOwnerSeesTheStats() throws Exception {
        when(analyticsClient.fetchStats(code)).thenReturn(new LinkStatsResponse(
                3,
                List.of(new LinkStatsResponse.HourCount(Instant.parse("2026-12-15T14:00:00Z"), 3)),
                List.of(new LinkStatsResponse.ReferrerCount("Direct", 3))));

        mockMvc.perform(get("/api/v1/links/" + code + "/stats").header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClicks").value(3))
                .andExpect(jsonPath("$.clicksPerHour[0].clicks").value(3))
                .andExpect(jsonPath("$.topReferrers[0].referrer").value("Direct"));
    }

    @Test
    void someoneElseGetsNotFoundAndAnalyticsIsNeverAsked() throws Exception {
        mockMvc.perform(get("/api/v1/links/" + code + "/stats").header("Authorization", "Bearer " + bob))
                .andExpect(status().isNotFound());

        verify(analyticsClient, never()).fetchStats(anyString());
    }

    @Test
    void anUnknownLinkIsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/links/zzzzzz/stats").header("Authorization", "Bearer " + alice))
                .andExpect(status().isNotFound());
    }

    @Test
    void needsALogin() throws Exception {
        mockMvc.perform(get("/api/v1/links/" + code + "/stats")).andExpect(status().isUnauthorized());
    }

    @Test
    void saysServiceUnavailableWhenAnalyticsIsDown() throws Exception {
        when(analyticsClient.fetchStats(code))
                .thenThrow(new StatsUnavailableException("Stats are not available right now", new RuntimeException("down")));

        mockMvc.perform(get("/api/v1/links/" + code + "/stats").header("Authorization", "Bearer " + alice))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("Stats unavailable"));
    }

    private String createLink(String token) throws Exception {
        String body = mockMvc.perform(post("/api/v1/links")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\": \"https://example.com/stats\"}"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.code");
    }
}
