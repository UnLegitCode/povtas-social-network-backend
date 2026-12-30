package ru.unlegit.povtassocialnetwork.account.internal.dto;

public record ProfileSettingsResponse(
        String profileVisibility,
        boolean emailNotificationsEnabled
) {
}
