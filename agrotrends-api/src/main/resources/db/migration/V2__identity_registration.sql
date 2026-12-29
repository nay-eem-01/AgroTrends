CREATE TABLE identity_account (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name varchar(120) NOT NULL,
    preferred_lang varchar(2) NOT NULL,
    email varchar(254) UNIQUE,
    mobile_number varchar(16) UNIQUE,
    password_hash varchar(60) NOT NULL,
    created_by varchar(255) NOT NULL,
    creation_date timestamptz NOT NULL,
    last_modified_by varchar(255) NOT NULL,
    last_modified_date timestamptz NOT NULL,
    email_verified_at timestamptz,
    phone_verified_at timestamptz,
    email_token_hash varchar(64) UNIQUE,
    email_expires_at timestamptz,
    phone_code_hash varchar(64),
    phone_expires_at timestamptz,
    failed_attempts integer NOT NULL DEFAULT 0,
    CHECK (email IS NOT NULL OR mobile_number IS NOT NULL),
    CHECK (email = lower(email)),
    CHECK ((email_token_hash IS NULL) = (email_expires_at IS NULL)),
    CHECK ((phone_code_hash IS NULL) = (phone_expires_at IS NULL))
);

CREATE TABLE identity_grant (
    account_id bigint REFERENCES identity_account ON DELETE CASCADE,
    role_name varchar(64) NOT NULL,
    PRIMARY KEY (account_id, role_name)
);
