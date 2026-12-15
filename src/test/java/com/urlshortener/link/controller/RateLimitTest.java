package com.urlshortener.link.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.link.AbstractIntegrationTest;
import com.urlshortener.link.TestAuth;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

// Rate limits through the whole app, with low limits so they are easy to reach.
// Each test uses its own fake IP address so the tests do not use up each other's limits.
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "app.rate-limit.anonymous-create.capacity=3",
        "app.rate-limit.user-create.capacity=5",
        "app.rate-limit.auth.capacity=10"
})
class RateLimitTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void limitsLinkCreationWithoutALoginByIpAddress() throws Exception {
        for (int i = 0; i < 3; i++) {
            createLink("10.1.0.1", null).andExpect(status().isCreated());
        }

        createLink("10.1.0.1", null)
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Too many requests"))
                .andExpect(jsonPath("$.detail").value(containsString("Try again in")))
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void aDifferentIpAddressHasItsOwnLimit() throws Exception {
        for (int i = 0; i < 3; i++) {
            createLink("10.2.0.1", null);
        }
        createLink("10.2.0.1", null).andExpect(status().isTooManyRequests());

        createLink("10.2.0.2", null).andExpect(status().isCreated());
    }

    @Test
    void retryAfterIsAWholeNumberOfSeconds() throws Exception {
        for (int i = 0; i < 3; i++) {
            createLink("10.3.0.1", null);
        }

        String retryAfter = createLink("10.3.0.1", null)
                .andReturn().getResponse().getHeader("Retry-After");

        assertThat(Long.parseLong(retryAfter)).isPositive();
    }

    @Test
    void loggedInUsersAreLimitedPerUserNotPerIpAddress() throws Exception {
        String token = TestAuth.registerAndLogin(mockMvc);

        // The same IP address that is already blocked for anonymous requests
        for (int i = 0; i < 3; i++) {
            createLink("10.4.0.1", null);
        }
        createLink("10.4.0.1", null).andExpect(status().isTooManyRequests());

        // The logged-in user still has a higher limit of 5
        for (int i = 0; i < 5; i++) {
            createLink("10.4.0.1", token).andExpect(status().isCreated());
        }
        createLink("10.4.0.1", token).andExpect(status().isTooManyRequests());
    }

    @Test
    void oneUserReachingTheLimitDoesNotBlockAnotherUser() throws Exception {
        String busyUser = TestAuth.registerAndLogin(mockMvc);
        String otherUser = TestAuth.registerAndLogin(mockMvc);
        for (int i = 0; i < 5; i++) {
            createLink("10.5.0.1", busyUser);
        }
        createLink("10.5.0.1", busyUser).andExpect(status().isTooManyRequests());

        createLink("10.5.0.1", otherUser).andExpect(status().isCreated());
    }

    @Test
    void limitsLoginAttemptsByIpAddress() throws Exception {
        String email = TestAuth.newEmail();
        for (int i = 0; i < 10; i++) {
            login("10.6.0.1", email, "wrong-password").andExpect(status().isUnauthorized());
        }

        login("10.6.0.1", email, "wrong-password")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    private ResultActions createLink(String fromIp, String token) throws Exception {
        var request = post("/api/v1/links")
                .with(remoteAddress(fromIp))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"longUrl\": \"https://example.com/limited\"}");
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mockMvc.perform(request);
    }

    private ResultActions login(String fromIp, String email, String password) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                .with(remoteAddress(fromIp))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }

    // Makes the request look like it came from the given IP address
    private org.springframework.test.web.servlet.request.RequestPostProcessor remoteAddress(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }
}
