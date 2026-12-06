ALTER TABLE app_auth.users
    ADD COLUMN IF NOT EXISTS failed_login_attempts INTEGER NOT NULL DEFAULT 0;

ALTER TABLE app_auth.users
    ADD COLUMN IF NOT EXISTS lockout_until TIMESTAMP(6);

CREATE TABLE IF NOT EXISTS app_auth.password_reset_tokens (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    user_id UUID NOT NULL,
    code_hash VARCHAR(255) NOT NULL,
    code_expires_at TIMESTAMP(6) NOT NULL,
    failed_attempts INTEGER NOT NULL DEFAULT 0,
    verified_at TIMESTAMP(6),
    reset_token_hash VARCHAR(64),
    reset_token_expires_at TIMESTAMP(6),
    used_at TIMESTAMP(6),
    invalidated BOOLEAN NOT NULL DEFAULT FALSE,
    CONSTRAINT fk_password_reset_tokens_user
        FOREIGN KEY (user_id) REFERENCES app_auth.users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_password_reset_tokens_user_created
    ON app_auth.password_reset_tokens (user_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_password_reset_tokens_reset_token_hash
    ON app_auth.password_reset_tokens (reset_token_hash);

CREATE TABLE IF NOT EXISTS app_auth.password_history (
    id UUID PRIMARY KEY,
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    user_id UUID NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    CONSTRAINT fk_password_history_user
        FOREIGN KEY (user_id) REFERENCES app_auth.users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_password_history_user_created
    ON app_auth.password_history (user_id, created_at DESC);

INSERT INTO app_auth.password_history (id, created_at, updated_at, user_id, password_hash)
SELECT gen_random_uuid(), u.created_at, NOW(), u.id, u.password
FROM app_auth.users u
WHERE NOT EXISTS (
    SELECT 1
    FROM app_auth.password_history ph
    WHERE ph.user_id = u.id
      AND ph.password_hash = u.password
);
