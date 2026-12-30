package ru.unlegit.povtassocialnetwork.account.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateProfileSettingsRequest(
        @NotBlank @Size(max = 255) String profileVisibility,
        @NotNull Boolean emailNotificationsEnabled
) {
}
