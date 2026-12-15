package com.urlshortener.link.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.urlshortener.link.AbstractIntegrationTest;
import com.urlshortener.link.TestAuth;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

// Register and login, with a real database
@AutoConfigureMockMvc
class AuthControllerTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void registersAUser() throws Exception {
        String email = TestAuth.newEmail();

        register(email, TestAuth.PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(content().string(not(containsString("password"))));
    }

    @Test
    void storesAHashNotThePassword() throws Exception {
        String email = TestAuth.newEmail();
        register(email, TestAuth.PASSWORD);

        String stored = jdbc.queryForObject("SELECT password_hash FROM users WHERE email = ?", String.class, email);

        assertThat(stored)
                .isNotEqualTo(TestAuth.PASSWORD)
                .startsWith("$2");   // BCrypt hashes start with $2
    }

    @Test
    void treatsEmailsAsCaseInsensitive() throws Exception {
        String email = TestAuth.newEmail();
        register(email, TestAuth.PASSWORD).andExpect(status().isCreated());

        register(email.toUpperCase(), TestAuth.PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Email already registered"));
    }

    @Test
    void rejectsADuplicateEmail() throws Exception {
        String email = TestAuth.newEmail();
        register(email, TestAuth.PASSWORD).andExpect(status().isCreated());

        register(email, "another-password").andExpect(status().isConflict());
    }

    @Test
    void rejectsAnInvalidEmailAndAShortPassword() throws Exception {
        register("not-an-email", TestAuth.PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("valid email")));

        register(TestAuth.newEmail(), "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("between 8 and 72")));
    }

    @Test
    void logsInAndReturnsAToken() throws Exception {
        String email = TestAuth.newEmail();
        register(email, TestAuth.PASSWORD);

        login(email, TestAuth.PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(3600));
    }

    @Test
    void loginIgnoresEmailCase() throws Exception {
        String email = TestAuth.newEmail();
        register(email, TestAuth.PASSWORD);

        login(email.toUpperCase(), TestAuth.PASSWORD).andExpect(status().isOk());
    }

    @Test
    void rejectsAWrongPasswordAndAnUnknownEmailWithTheSameMessage() throws Exception {
        String email = TestAuth.newEmail();
        register(email, TestAuth.PASSWORD);

        login(email, "wrong-password")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));
        login(TestAuth.newEmail(), TestAuth.PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Invalid email or password"));
    }

    private ResultActions register(String email, String password) throws Exception {
        return send("/api/v1/auth/register", email, password);
    }

    private ResultActions login(String email, String password) throws Exception {
        return send("/api/v1/auth/login", email, password);
    }

    private ResultActions send(String url, String email, String password) throws Exception {
        return mockMvc.perform(post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }
}
