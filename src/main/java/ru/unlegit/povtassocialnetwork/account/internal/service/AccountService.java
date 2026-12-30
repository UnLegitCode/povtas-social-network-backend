package ru.unlegit.povtassocialnetwork.account.internal.service;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import ru.unlegit.povtassocialnetwork.account.AccountAccess;
import ru.unlegit.povtassocialnetwork.account.AccountStatus;
import ru.unlegit.povtassocialnetwork.account.RequireCurrentAccount;
import ru.unlegit.povtassocialnetwork.account.UserAccount;
import ru.unlegit.povtassocialnetwork.account.internal.dto.AcademicAffiliationResponse;
import ru.unlegit.povtassocialnetwork.account.internal.dto.AccountDetailsResponse;
import ru.unlegit.povtassocialnetwork.account.internal.dto.CreateAcademicAffiliationRequest;
import ru.unlegit.povtassocialnetwork.account.internal.dto.ProfileSettingsResponse;
import ru.unlegit.povtassocialnetwork.account.internal.dto.RegisterAccountRequest;
import ru.unlegit.povtassocialnetwork.account.internal.dto.UpdateProfileRequest;
import ru.unlegit.povtassocialnetwork.account.internal.dto.UpdateProfileSettingsRequest;
import ru.unlegit.povtassocialnetwork.account.internal.dto.UserProfileResponse;
import ru.unlegit.povtassocialnetwork.account.internal.mapper.AccountDtoMapper;
import ru.unlegit.povtassocialnetwork.account.internal.model.AcademicAffiliation;
import ru.unlegit.povtassocialnetwork.account.internal.model.AffiliationVerificationStatus;
import ru.unlegit.povtassocialnetwork.account.internal.model.ProfileVisibility;
import ru.unlegit.povtassocialnetwork.account.internal.model.UserProfile;
import ru.unlegit.povtassocialnetwork.account.internal.repository.AcademicAffiliationRepository;
import ru.unlegit.povtassocialnetwork.account.internal.repository.UserAccountRepository;
import ru.unlegit.povtassocialnetwork.account.internal.repository.UserProfileRepository;
import ru.unlegit.povtassocialnetwork.account.internal.security.ProfileAuthorization;
import ru.unlegit.povtassocialnetwork.support.BusinessConflictException;

import java.time.Instant;
import java.util.Locale;
import java.util.NoSuchElementException;

@Service
@RequireCurrentAccount
@Validated
@Transactional
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AccountService {
    public record Registered(long userId) {}
    UserAccountRepository accounts;
    UserProfileRepository profiles;
    AcademicAffiliationRepository affiliations;
    AccountAccess accountAccess;
    ProfileAuthorization profileAuthorization;
    PasswordEncoder passwordEncoder;
    AccountDtoMapper mapper;
    org.springframework.context.ApplicationEventPublisher events;

    @PreAuthorize("permitAll()")
    public AccountDetailsResponse register(@NotNull @Valid RegisterAccountRequest request) {
        String email = request.email().strip().toLowerCase(Locale.ROOT);
        if (accounts.existsByEmailIgnoreCase(email)) {
            throw new BusinessConflictException("Email is already registered");
        }
        UserAccount account = new UserAccount();
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(request.password()));
        account.setAccountStatus(AccountStatus.ACTIVE);
        account = accounts.save(account);
        var profile = new UserProfile();
        profile.setUser(account);
        profile.setDisplayName(request.displayName() == null ? "User " + account.getUserId() : request.displayName().strip());
        profile.setProfileVisibility(ProfileVisibility.PRIVATE);
        profiles.save(profile);
        events.publishEvent(new Registered(account.getUserId()));
        return mapper.toResponse(account);
    }

    @Transactional(readOnly = true)
    public AccountDetailsResponse getOwnAccount(Long actorId) {
        return mapper.toResponse(accountAccess.requireActive(actorId));
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(Long actorId, Long userId) {
        accountAccess.requireActive(userId);
        UserProfile profile = requireProfile(userId);
        profileAuthorization.requireReadable(profile);
        return mapper.toResponse(profile);
    }

    public UserProfileResponse updateProfile(Long actorId, @NotNull @Valid UpdateProfileRequest request) {
        UserAccount account = accountAccess.lockActive(actorId);
        UserProfile profile = profiles.findById(actorId).orElseGet(() -> {
            UserProfile created = new UserProfile();
            created.setUser(account);
            created.setProfileVisibility(ProfileVisibility.PRIVATE);
            return created;
        });
        profile.setDisplayName(request.displayName().strip());
        profile.setBio(request.bio());
        profile.setUniversity(request.university());
        profile.setDepartment(request.department());
        if (request.profileVisibility() != null) {
            profile.setProfileVisibility(request.profileVisibility());
        }
        return mapper.toResponse(profiles.save(profile));
    }

    @Transactional(readOnly = true)
    public ProfileSettingsResponse getOwnSettings(Long actorId) {
        accountAccess.requireActive(actorId);
        return mapper.toSettingsResponse(requireProfile(actorId));
    }

    public ProfileSettingsResponse updateSettings(Long actorId, @NotNull @Valid UpdateProfileSettingsRequest request) {
        accountAccess.lockActive(actorId);
        UserProfile profile = requireProfile(actorId);
        profile.setProfileVisibility(ProfileVisibility.valueOf(request.profileVisibility().strip().toUpperCase(Locale.ROOT)));
        profile.setEmailNotificationsEnabled(request.emailNotificationsEnabled());
        return mapper.toSettingsResponse(profile);
    }

    public AcademicAffiliationResponse submitAffiliation(Long actorId,
            @NotNull @Valid CreateAcademicAffiliationRequest request) {
        AcademicAffiliation affiliation = new AcademicAffiliation();
        affiliation.setUser(accountAccess.requireActive(actorId));
        affiliation.setAcademicRole(request.academicRole().strip());
        affiliation.setStartsAt(request.startsAt());
        affiliation.setEndsAt(request.endsAt());
        affiliation.setVerificationStatus(AffiliationVerificationStatus.PENDING);
        return mapper.toResponse(affiliations.save(affiliation));
    }

    @Transactional(readOnly = true)
    public Page<AcademicAffiliationResponse> getOwnAffiliations(Long actorId, Pageable pageable) {
        accountAccess.requireActive(actorId);
        return affiliations.findByUser_UserId(actorId, pageable).map(mapper::toResponse);
    }

    @PreAuthorize("hasAuthority('academic:verify')")
    public AcademicAffiliationResponse verifyAffiliation(Long affiliationId) {
        AcademicAffiliation affiliation = lockAffiliation(affiliationId);
        if (affiliation.getVerificationStatus() != AffiliationVerificationStatus.PENDING) {
            throw new BusinessConflictException("Academic affiliation has already been reviewed");
        }
        if (affiliation.getEndsAt() != null && !affiliation.getEndsAt().isAfter(Instant.now())) {
            throw new BusinessConflictException("Academic affiliation has ended");
        }
        affiliation.setVerificationStatus(AffiliationVerificationStatus.VERIFIED);
        return mapper.toResponse(affiliation);
    }

    public AcademicAffiliationResponse endAffiliation(Long actorId, Long affiliationId) {
        accountAccess.requireActive(actorId);
        AcademicAffiliation affiliation = lockAffiliation(affiliationId);
        accountAccess.requireCurrentUser(affiliation.getUser().getUserId());
        Instant now = Instant.now();
        if (now.isBefore(affiliation.getStartsAt())) {
            throw new BusinessConflictException("Academic affiliation has not started");
        }
        if (affiliation.getEndsAt() == null || affiliation.getEndsAt().isAfter(now)) {
            affiliation.setEndsAt(now);
        }
        return mapper.toResponse(affiliation);
    }

    private AcademicAffiliation lockAffiliation(Long id) {
        return affiliations.findLockedByAffiliationId(id)
                .orElseThrow(() -> new NoSuchElementException("Academic affiliation not found"));
    }

    private UserProfile requireProfile(Long userId) {
        return profiles.findById(userId).orElseThrow(() -> new NoSuchElementException("Profile not found"));
    }
}
