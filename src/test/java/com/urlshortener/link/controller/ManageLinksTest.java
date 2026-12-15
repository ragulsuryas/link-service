package com.urlshortener.link.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.urlshortener.link.AbstractIntegrationTest;
import com.urlshortener.link.TestAuth;
import com.urlshortener.link.service.Base62;
import com.urlshortener.link.service.CodeShuffler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

// Listing and deleting your own links, with a real database
@AutoConfigureMockMvc
class ManageLinksTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    CodeShuffler shuffler;

    String alice;
    String bob;

    @BeforeEach
    void logIn() throws Exception {
        alice = TestAuth.registerAndLogin(mockMvc);
        bob = TestAuth.registerAndLogin(mockMvc);
    }

    @Test
    void listsOnlyMyLinksNewestFirst() throws Exception {
        createLink(alice, "https://example.com/first");
        createLink(alice, "https://example.com/second");
        createLink(bob, "https://example.com/bobs");

        mockMvc.perform(get("/api/v1/links").header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].longUrl").value("https://example.com/second"))
                .andExpect(jsonPath("$.items[1].longUrl").value("https://example.com/first"));
    }

    @Test
    void anUserWithNoLinksGetsAnEmptyList() throws Exception {
        mockMvc.perform(get("/api/v1/links").header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0))
                .andExpect(jsonPath("$.totalItems").value(0));
    }

    @Test
    void listsOnePageAtATime() throws Exception {
        for (int i = 1; i <= 3; i++) {
            createLink(alice, "https://example.com/" + i);
        }

        mockMvc.perform(get("/api/v1/links?page=1&size=2").header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].longUrl").value("https://example.com/1"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalItems").value(3));
    }

    @Test
    void aHugePageSizeIsCapped() throws Exception {
        mockMvc.perform(get("/api/v1/links?size=100000").header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50));
    }

    @Test
    void listingNeedsALogin() throws Exception {
        mockMvc.perform(get("/api/v1/links")).andExpect(status().isUnauthorized());
    }

    @Test
    void deletesMyLink() throws Exception {
        String code = createLink(alice, "https://example.com/mine");

        mockMvc.perform(delete("/api/v1/links/" + code).header("Authorization", "Bearer " + alice))
                .andExpect(status().isNoContent());

        assertThat(rowsFor(code)).isZero();
    }

    @Test
    void cannotDeleteSomeoneElsesLink() throws Exception {
        String code = createLink(alice, "https://example.com/alices");

        mockMvc.perform(delete("/api/v1/links/" + code).header("Authorization", "Bearer " + bob))
                .andExpect(status().isNotFound());

        assertThat(rowsFor(code)).isEqualTo(1);   // still there
    }

    @Test
    void deletingAnUnknownLinkIsNotFound() throws Exception {
        mockMvc.perform(delete("/api/v1/links/zzzzzz").header("Authorization", "Bearer " + alice))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletingACodeThatIsNotValidIsNotFound() throws Exception {
        mockMvc.perform(delete("/api/v1/links/not-a-code!").header("Authorization", "Bearer " + alice))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletingNeedsALogin() throws Exception {
        String code = createLink(alice, "https://example.com/needs-login");

        mockMvc.perform(delete("/api/v1/links/" + code)).andExpect(status().isUnauthorized());

        assertThat(rowsFor(code)).isEqualTo(1);
    }

    private String createLink(String token, String longUrl) throws Exception {
        String body = mockMvc.perform(post("/api/v1/links")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"longUrl\": \"" + longUrl + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.code");
    }

    private long rowsFor(String code) {
        return jdbc.queryForObject("SELECT count(*) FROM links WHERE id = ?", Long.class, shuffler.unshuffle(Base62.decode(code)));
    }
}
