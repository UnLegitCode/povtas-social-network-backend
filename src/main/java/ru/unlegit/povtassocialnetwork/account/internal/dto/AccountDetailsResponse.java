package ru.unlegit.povtassocialnetwork.account.internal.dto;

import java.time.Instant;

/** Account information for the authenticated account owner. */
public record AccountDetailsResponse(
        Long userId,
        String email,
        Instant emailVerifiedAt,
        String accountStatus
) {
}
