package com.urlshortener.link;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class LinkServiceApplicationTests extends AbstractIntegrationTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void migrationCreatesTableAndSequence() {
        Integer tables = jdbc.queryForObject(
                "SELECT count(*) FROM information_schema.tables WHERE table_name = 'links'", Integer.class);
        Integer sequences = jdbc.queryForObject(
                "SELECT count(*) FROM pg_sequences WHERE sequencename = 'link_id_seq'", Integer.class);

        assertThat(tables).isEqualTo(1);
        assertThat(sequences).isEqualTo(1);
    }
}
