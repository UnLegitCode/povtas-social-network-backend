package ru.unlegit.povtassocialnetwork.account.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @NotBlank @Size(max = 255) String displayName,
        @jakarta.validation.constraints.Size(max = 10000) String bio,
        @jakarta.validation.constraints.Size(max = 255) String university, @jakarta.validation.constraints.Size(max = 255) String department, ru.unlegit.povtassocialnetwork.account.internal.model.ProfileVisibility profileVisibility
) {
    public UpdateProfileRequest(String displayName, String bio) {
        this(displayName, bio, null, null, null);
    }
}
