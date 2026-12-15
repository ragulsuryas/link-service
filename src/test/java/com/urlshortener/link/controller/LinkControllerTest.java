package com.urlshortener.link.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.urlshortener.link.AbstractIntegrationTest;
import com.urlshortener.link.TestAuth;
import com.urlshortener.link.service.Base62;
import com.urlshortener.link.service.CodeShuffler;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

// Full flow with a real database: HTTP request -> security -> controller -> service -> PostgreSQL
@AutoConfigureMockMvc
class LinkControllerTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    CodeShuffler shuffler;

    String token;

    @BeforeEach
    void logIn() throws Exception {
        token = TestAuth.registerAndLogin(mockMvc);
    }

    @Test
    void createsAShortLink() throws Exception {
        ResultActions result = postLink("""
                {"longUrl": "https://example.com/some/long/path"}
                """);

        result.andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("http://localhost:8082/")))
                .andExpect(jsonPath("$.code").isNotEmpty())
                .andExpect(jsonPath("$.shortUrl").value(startsWith("http://localhost:8082/")))
                .andExpect(jsonPath("$.longUrl").value("https://example.com/some/long/path"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").doesNotExist());
    }

    @Test
    void createsAShortLinkWithAnExpiry() throws Exception {
        String expiresAt = Instant.now().plus(7, ChronoUnit.DAYS).toString();

        postLink("{\"longUrl\": \"https://example.com\", \"expiresAt\": \"" + expiresAt + "\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty());
    }

    @Test
    void theLinkIsOwnedByTheLoggedInUser() throws Exception {
        String body = postLink("{\"longUrl\": \"https://example.com/owned\"}")
                .andReturn().getResponse().getContentAsString();
        long linkId = shuffler.unshuffle(Base62.decode(JsonPath.read(body, "$.code")));

        Long ownerId = jdbc.queryForObject("SELECT owner_id FROM links WHERE id = ?", Long.class, linkId);
        Long userId = jdbc.queryForObject(
                "SELECT id FROM users ORDER BY created_at DESC LIMIT 1", Long.class);

        assertThat(ownerId).isEqualTo(userId);
    }

    @Test
    void twoLinksGetDifferentCodes() throws Exception {
        String first = postLink("{\"longUrl\": \"https://example.com/1\"}")
                .andReturn().getResponse().getContentAsString();
        String second = postLink("{\"longUrl\": \"https://example.com/2\"}")
                .andReturn().getResponse().getContentAsString();

        String firstCode = JsonPath.read(first, "$.code");
        String secondCode = JsonPath.read(second, "$.code");
        assertThat(firstCode).isNotEqualTo(secondCode);
    }

    @Test
    void anyoneCanCreateALinkWithoutLoggingIn() throws Exception {
        String body = mockMvc.perform(post("/api/v1/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\": \"https://example.com/anonymous\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())   // expires after 30 days
                .andReturn().getResponse().getContentAsString();
        long linkId = shuffler.unshuffle(Base62.decode(JsonPath.read(body, "$.code")));

        Long ownerId = jdbc.queryForObject("SELECT owner_id FROM links WHERE id = ?", Long.class, linkId);
        assertThat(ownerId).isNull();
    }

    @Test
    void aLinkCreatedWithoutLoggingInCannotLiveLongerThan30Days() throws Exception {
        String inAYear = Instant.now().plus(365, ChronoUnit.DAYS).toString();

        String body = mockMvc.perform(post("/api/v1/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\": \"https://example.com\", \"expiresAt\": \"" + inAYear + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Instant expiresAt = Instant.parse(JsonPath.read(body, "$.expiresAt"));
        assertThat(expiresAt).isBefore(Instant.now().plus(31, ChronoUnit.DAYS));
    }

    @Test
    void aLoggedInLinkHasNoForcedExpiry() throws Exception {
        postLink("{\"longUrl\": \"https://example.com/forever\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expiresAt").doesNotExist());
    }

    // A bad token is an error, not a silent downgrade to an anonymous request
    @Test
    void rejectsAnInvalidTokenEvenThoughLoginIsOptional() throws Exception {
        mockMvc.perform(post("/api/v1/links")
                        .header("Authorization", "Bearer not.a.real-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\": \"https://example.com\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Unauthorized"));
    }

    @Test
    void rejectsAMissingUrl() throws Exception {
        postLink("{}")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Validation failed"))
                .andExpect(jsonPath("$.detail").value(containsString("longUrl is required")));
    }

    @Test
    void rejectsAnUnsupportedScheme() throws Exception {
        postLink("{\"longUrl\": \"ftp://example.com/file\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid URL"));
    }

    @Test
    void rejectsAnInternalAddress() throws Exception {
        postLink("{\"longUrl\": \"http://169.254.169.254/latest/meta-data\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid URL"));
    }

    @Test
    void rejectsAnExpiryInThePast() throws Exception {
        String yesterday = Instant.now().minus(1, ChronoUnit.DAYS).toString();

        postLink("{\"longUrl\": \"https://example.com\", \"expiresAt\": \"" + yesterday + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid expiry"));
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        postLink("{not json")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    // Sends a create request as the logged-in user
    private ResultActions postLink(String json) throws Exception {
        return mockMvc.perform(post("/api/v1/links")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }
}
