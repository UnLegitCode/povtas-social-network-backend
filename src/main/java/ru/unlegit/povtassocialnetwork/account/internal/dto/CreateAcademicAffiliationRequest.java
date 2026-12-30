package ru.unlegit.povtassocialnetwork.account.internal.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateAcademicAffiliationRequest(
        @NotBlank @Size(max = 255) String academicRole,
        @NotNull Instant startsAt,
        Instant endsAt
) {
    @AssertTrue(message = "endsAt must be on or after startsAt")
    @JsonIgnore
    public boolean isPeriodValid() {
        return startsAt == null || endsAt == null || !endsAt.isBefore(startsAt);
    }
}
