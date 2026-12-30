package ru.unlegit.povtassocialnetwork.account.internal.dto;

import ru.unlegit.povtassocialnetwork.support.*;
import java.time.Instant;
import java.util.List;

public record UserProfileResponse(
        Long userId,
        String displayName,
        String bio,
        String profileVisibility,
        String university,
        String department,
        String avatarUrl,
        List<String> academicRoles,
        List<TopicSummaryResponse> topics,
        boolean isMentor,
        long communitiesCount,
        long projectsCount,
        long postsCount,
        Instant createdAt
) {
}
