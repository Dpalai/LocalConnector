
-- LocalConnector V2: Authentication session management

-- 1. Authentication sessions
CREATE TABLE auth_sessions (
                               id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

                               user_id UUID NOT NULL,

                               created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               expires_at TIMESTAMPTZ NOT NULL,
                               last_used_at TIMESTAMPTZ,

                               revoked_at TIMESTAMPTZ,

                               CONSTRAINT fk_auth_sessions_user
                                   FOREIGN KEY (user_id) REFERENCES users(id),

                               CONSTRAINT chk_auth_sessions_expiry
                                   CHECK (expires_at > created_at)
);

CREATE INDEX idx_auth_sessions_user_id
    ON auth_sessions(user_id);


-- 2. Refresh tokens
CREATE TABLE refresh_tokens (
                                id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

                                session_id UUID NOT NULL,

                                token_hash VARCHAR(64) NOT NULL UNIQUE,

                                created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                expires_at TIMESTAMPTZ NOT NULL,

                                revoked_at TIMESTAMPTZ,

                                replaced_by_token_id UUID,

    -- Required as the referenced key for the composite foreign key
                                CONSTRAINT uq_refresh_tokens_id_session
                                    UNIQUE (id, session_id),

                                CONSTRAINT fk_refresh_tokens_session
                                    FOREIGN KEY (session_id)
                                        REFERENCES auth_sessions(id),

    -- Replacement token must belong to the same session
                                CONSTRAINT fk_refresh_tokens_replacement
                                    FOREIGN KEY (replaced_by_token_id, session_id)
                                        REFERENCES refresh_tokens(id, session_id),

                                CONSTRAINT chk_refresh_tokens_expiry
                                    CHECK (expires_at > created_at),

                                CONSTRAINT chk_refresh_tokens_hash
                                    CHECK (token_hash ~ '^[0-9a-f]{64}$'),

    CONSTRAINT chk_refresh_tokens_not_self_replaced
        CHECK (
            replaced_by_token_id IS NULL
            OR replaced_by_token_id <> id
        )
);


-- 3. Indexes
CREATE INDEX idx_refresh_tokens_session_id
    ON refresh_tokens(session_id);

CREATE INDEX idx_refresh_tokens_replaced_by
    ON refresh_tokens(replaced_by_token_id);


-- 4. At most one non-revoked refresh token per session
CREATE UNIQUE INDEX uq_refresh_tokens_one_active_per_session
    ON refresh_tokens(session_id)
    WHERE revoked_at IS NULL;
