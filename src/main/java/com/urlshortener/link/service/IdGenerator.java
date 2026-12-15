package com.urlshortener.link.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class IdGenerator {

    private static final String NEXT_ID_SQL = "SELECT nextval('link_id_seq')";

    private final JdbcTemplate jdbcTemplate;

    public IdGenerator(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Each call gets a new number from the database sequence, even across several app instances
    public long nextId() {
        Long id = jdbcTemplate.queryForObject(NEXT_ID_SQL, Long.class);
        return id;
    }
}
