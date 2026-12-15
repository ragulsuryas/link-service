-- Source of unique IDs. The public short code is computed from the id
-- (Base62) and decoded back to the id on lookup, so it is not stored.
CREATE SEQUENCE link_id_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE links (
    id          BIGINT       PRIMARY KEY,
    long_url    TEXT         NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expires_at  TIMESTAMPTZ
);
