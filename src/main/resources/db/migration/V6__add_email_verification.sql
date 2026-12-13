ALTER TABLE app_auth.users
    ADD COLUMN IF NOT EXISTS email_verified BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE app_auth.users
    ADD COLUMN IF NOT EXISTS email_verified_at TIMESTAMP(6);

CREATE TABLE IF NOT EXISTS app_auth.email_verification_tokens (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    user_id UUID NOT NULL,
    code_hash VARCHAR(255) NOT NULL,
    code_expires_at TIMESTAMP(6) NOT NULL,
    failed_attempts INTEGER NOT NULL DEFAULT 0,
    verified_at TIMESTAMP(6),
    invalidated BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_email_verification_tokens_user
        FOREIGN KEY (user_id) REFERENCES app_auth.users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_email_verification_tokens_user_created
    ON app_auth.email_verification_tokens (user_id, created_at DESC);
