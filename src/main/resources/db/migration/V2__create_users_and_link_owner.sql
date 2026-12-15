CREATE TABLE users (
    id             BIGINT       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    email          VARCHAR(255) NOT NULL,
    password_hash  VARCHAR(100) NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_users_email UNIQUE (email)
);

-- Who owns the link. Empty for links created before accounts existed.
ALTER TABLE links ADD COLUMN owner_id BIGINT REFERENCES users (id);

CREATE INDEX idx_links_owner_id ON links (owner_id);
