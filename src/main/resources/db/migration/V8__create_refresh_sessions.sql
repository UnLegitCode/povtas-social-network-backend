CREATE TABLE refresh_session (
    session_id uuid PRIMARY KEY,
    user_id bigint NOT NULL REFERENCES user_account (user_id) ON DELETE CASCADE,
    expires_at timestamp(6) with time zone NOT NULL
);

CREATE INDEX refresh_session_user_idx ON refresh_session (user_id);
CREATE INDEX refresh_session_expiry_idx ON refresh_session (expires_at);

CREATE TABLE refresh_token (
    token_hash bytea PRIMARY KEY,
    session_id uuid NOT NULL REFERENCES refresh_session (session_id) ON DELETE CASCADE,
    consumed boolean NOT NULL DEFAULT false
);

CREATE INDEX refresh_token_session_idx ON refresh_token (session_id);
CREATE UNIQUE INDEX refresh_token_current_idx ON refresh_token (session_id) WHERE NOT consumed;
