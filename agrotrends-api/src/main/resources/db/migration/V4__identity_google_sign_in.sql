ALTER TABLE identity_account
    ADD COLUMN google_subject varchar(255) UNIQUE,
    ALTER COLUMN password_hash DROP NOT NULL,
    ADD CONSTRAINT identity_account_credential CHECK (password_hash IS NOT NULL OR google_subject IS NOT NULL);
