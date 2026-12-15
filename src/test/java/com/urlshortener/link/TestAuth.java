package com.urlshortener.link;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

// Helpers for tests that need a real user and a real login token
public final class TestAuth {

    public static final String PASSWORD = "correct-horse-battery";

    private TestAuth() {
    }

    // An email nobody has used yet, so tests do not clash with each other
    public static String newEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    public static void register(MockMvc mockMvc, String email) throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"));
    }

    // Registers a new user, logs in, and returns the token
    public static String registerAndLogin(MockMvc mockMvc) throws Exception {
        String email = newEmail();
        register(mockMvc, email);
        return login(mockMvc, email, PASSWORD);
    }

    public static String login(MockMvc mockMvc, String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }
}
