package ru.unlegit.povtassocialnetwork.account.internal.dto;

import java.time.Instant;

public record TokenResponse(String accessToken, String tokenType, long expiresIn,
                            String refreshToken, Instant refreshExpiresAt) {
    @Override
    public String toString() {
        return "TokenResponse[credentials redacted]";
    }
}
