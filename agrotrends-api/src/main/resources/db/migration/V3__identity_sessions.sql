CREATE TABLE identity_session (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id bigint NOT NULL REFERENCES identity_account ON DELETE CASCADE,
    refresh_token_hash varchar(64) UNIQUE,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_by varchar(255) NOT NULL,
    creation_date timestamptz NOT NULL,
    last_modified_by varchar(255) NOT NULL,
    last_modified_date timestamptz NOT NULL,
    CHECK ((revoked_at IS NULL) = (refresh_token_hash IS NOT NULL))
);

CREATE INDEX identity_session_account_idx ON identity_session (account_id);
