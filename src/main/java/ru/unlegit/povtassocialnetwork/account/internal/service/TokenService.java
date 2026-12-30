package ru.unlegit.povtassocialnetwork.account.internal.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.unlegit.povtassocialnetwork.account.AccountStatus;
import ru.unlegit.povtassocialnetwork.account.internal.dto.TokenResponse;
import ru.unlegit.povtassocialnetwork.account.internal.repository.RefreshSessionRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
public class TokenService {
    private static final Duration ACCESS_LIFETIME = Duration.ofMinutes(30);
    private static final Duration REFRESH_LIFETIME = Duration.ofDays(30);
    private final SecureRandom random = new SecureRandom();
    private final RefreshSessionRepository sessions;
    private final JwtEncoder encoder;

    public TokenResponse start(long userId) {
        UUID sessionId = UUID.randomUUID();
        Instant expiresAt = Instant.now().truncatedTo(ChronoUnit.SECONDS).plus(REFRESH_LIFETIME);
        sessions.create(sessionId, userId, expiresAt);
        return issue(sessionId, userId, expiresAt);
    }

    public Optional<TokenResponse> refresh(String token) {
        byte[] hash = digest(token);
        return sessions.lockByToken(hash).flatMap(session -> {
            if (session.status() != AccountStatus.ACTIVE || !session.expiresAt().isAfter(Instant.now())
                    || !sessions.consume(hash)) {
                // Commit revocation on replay, including any replacement issued by a concurrent request.
                sessions.revoke(session.id());
                return Optional.empty();
            }
            return Optional.of(issue(session.id(), session.userId(), session.expiresAt()));
        });
    }

    public void logout(String token) {
        sessions.lockByToken(digest(token)).ifPresent(session -> sessions.revoke(session.id()));
    }

    private TokenResponse issue(UUID sessionId, long userId, Instant refreshExpiresAt) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        sessions.store(sessionId, digest(refreshToken));

        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .claim("sid", sessionId.toString())
                .subject(Long.toString(userId))
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plus(ACCESS_LIFETIME))
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        var accessToken = encoder.encode(JwtEncoderParameters.from(header, claims));
        return new TokenResponse(accessToken.getTokenValue(), "Bearer", ACCESS_LIFETIME.toSeconds(),
                refreshToken, refreshExpiresAt);
    }

    private static byte[] digest(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
