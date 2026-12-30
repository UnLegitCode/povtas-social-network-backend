package ru.unlegit.povtassocialnetwork.account.internal.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import ru.unlegit.povtassocialnetwork.account.AccountStatus;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class RefreshSessionRepository {
    private final JdbcTemplate jdbc;

    public void create(UUID sessionId, long userId, Instant expiresAt) {
        jdbc.update("DELETE FROM refresh_session WHERE expires_at <= CURRENT_TIMESTAMP");
        jdbc.update("INSERT INTO refresh_session (session_id, user_id, expires_at) VALUES (?, ?, ?)",
                sessionId, userId, Timestamp.from(expiresAt));
    }

    public void store(UUID sessionId, byte[] hash) {
        jdbc.update("INSERT INTO refresh_token (session_id, token_hash) VALUES (?, ?)", sessionId, hash);
    }

    public Optional<Session> lockByToken(byte[] hash) {
        return jdbc.query("""
                SELECT s.session_id, s.user_id, s.expires_at, a.account_status, s.expires_at <= clock_timestamp() expired
                FROM refresh_token t
                JOIN refresh_session s ON s.session_id = t.session_id
                JOIN user_account a ON a.user_id = s.user_id
                WHERE t.token_hash = ?
                FOR UPDATE OF s
                """, (rs, row) -> new Session(rs.getObject("session_id", UUID.class), rs.getLong("user_id"),
                rs.getBoolean("expired") ? Instant.EPOCH : rs.getTimestamp("expires_at").toInstant(), AccountStatus.valueOf(rs.getString("account_status"))),
                hash).stream().findFirst();
    }

    public boolean consume(byte[] hash) {
        return jdbc.update("UPDATE refresh_token SET consumed = true WHERE token_hash = ? AND NOT consumed",
                hash) == 1;
    }

    public void revoke(UUID sessionId) {
        jdbc.update("DELETE FROM refresh_session WHERE session_id = ?", sessionId);
    }

    public record Session(UUID id, long userId, Instant expiresAt, AccountStatus status) {
    }
}
