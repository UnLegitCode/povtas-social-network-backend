package ru.unlegit.povtassocialnetwork.account.internal.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;
import ru.unlegit.povtassocialnetwork.account.UserAccount;
import ru.unlegit.povtassocialnetwork.account.internal.dto.AcademicAffiliationResponse;
import ru.unlegit.povtassocialnetwork.account.internal.dto.AccountDetailsResponse;
import ru.unlegit.povtassocialnetwork.account.internal.dto.ProfileSettingsResponse;
import ru.unlegit.povtassocialnetwork.account.internal.dto.UserProfileResponse;
import ru.unlegit.povtassocialnetwork.account.internal.model.AcademicAffiliation;
import ru.unlegit.povtassocialnetwork.account.internal.model.UserProfile;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface AccountDtoMapper {
    AccountDetailsResponse toResponse(UserAccount account);

    @org.mapstruct.Mapping(target = "university", ignore = true)
    @org.mapstruct.Mapping(target = "department", ignore = true)
    @org.mapstruct.Mapping(target = "avatarUrl", ignore = true)
    @org.mapstruct.Mapping(target = "academicRoles", ignore = true)
    @org.mapstruct.Mapping(target = "topics", ignore = true)
    @org.mapstruct.Mapping(target = "isMentor", ignore = true)
    @org.mapstruct.Mapping(target = "communitiesCount", ignore = true)
    @org.mapstruct.Mapping(target = "projectsCount", ignore = true)
    @org.mapstruct.Mapping(target = "postsCount", ignore = true)
    @org.mapstruct.Mapping(target = "createdAt", ignore = true)
    UserProfileResponse toResponse(UserProfile profile);

    ProfileSettingsResponse toSettingsResponse(UserProfile profileSettings);

    @Mapping(target = "userId", source = "user.userId")
    AcademicAffiliationResponse toResponse(AcademicAffiliation affiliation);
}
