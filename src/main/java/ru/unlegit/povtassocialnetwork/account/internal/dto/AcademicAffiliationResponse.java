package ru.unlegit.povtassocialnetwork.account.internal.dto;

import java.time.Instant;

public record AcademicAffiliationResponse(
        Long affiliationId,
        Long userId,
        String academicRole,
        String verificationStatus,
        Instant startsAt,
        Instant endsAt
) {
}
