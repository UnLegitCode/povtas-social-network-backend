package ru.unlegit.povtassocialnetwork.account.internal.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.unlegit.povtassocialnetwork.account.AccountAccess;
import ru.unlegit.povtassocialnetwork.account.AccountStatus;
import ru.unlegit.povtassocialnetwork.account.UserAccount;
import ru.unlegit.povtassocialnetwork.account.internal.dto.RegisterAccountRequest;
import ru.unlegit.povtassocialnetwork.account.internal.dto.UpdateProfileRequest;
import ru.unlegit.povtassocialnetwork.account.internal.dto.UpdateProfileSettingsRequest;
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
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {
    private static final long USER = 1L;
    private static final long AFFILIATION = 2L;

    @Mock private UserAccountRepository accounts;
    @Mock private UserProfileRepository profiles;
    @Mock private AcademicAffiliationRepository affiliations;
    @Mock private AccountAccess access;
    @Mock private ProfileAuthorization authorization;
    @Mock private PasswordEncoder passwords;
    private AccountService service;

    @BeforeEach
    void setUp() {
        service = new AccountService(accounts, profiles, affiliations, access, authorization, passwords,
                Mappers.getMapper(AccountDtoMapper.class), event -> {});
    }

    @Test
    void registersAnActiveAccountWithNormalizedEmailAndEncodedPassword() {
        when(passwords.encode("raw-password")).thenReturn("encoded-password");
        when(accounts.save(any(UserAccount.class))).thenAnswer(invocation -> {
            UserAccount account = invocation.getArgument(0);
            org.springframework.test.util.ReflectionTestUtils.setField(account, "userId", USER);
            return account;
        });

        var response = service.register(new RegisterAccountRequest("  Student@EXAMPLE.ORG  ", "raw-password"));

        var account = ArgumentCaptor.forClass(UserAccount.class);
        verify(accounts).existsByEmailIgnoreCase("student@example.org");
        verify(accounts).save(account.capture());
        var profile = ArgumentCaptor.forClass(UserProfile.class);
        verify(profiles).save(profile.capture());
        assertEquals("User 1", profile.getValue().getDisplayName());
        assertEquals(ProfileVisibility.PRIVATE, profile.getValue().getProfileVisibility());
        assertEquals("student@example.org", response.email());
        assertEquals("encoded-password", account.getValue().getPasswordHash());
        assertEquals(AccountStatus.ACTIVE, account.getValue().getAccountStatus());
    }

    @Test
    void duplicateEmailStopsBeforeEncodingOrSaving() {
        when(accounts.existsByEmailIgnoreCase("student@example.org")).thenReturn(true);

        assertThrows(BusinessConflictException.class,
                () -> service.register(new RegisterAccountRequest("Student@Example.org", "raw-password")));

        verifyNoInteractions(passwords);
        verify(accounts, never()).save(any(UserAccount.class));
    }

    @Test
    void createsPrivateProfileByDefault() {
        var account = new UserAccount();
        when(access.lockActive(USER)).thenReturn(account);
        when(profiles.save(any(UserProfile.class))).thenAnswer(returnsFirstArg());

        var response = service.updateProfile(USER, new UpdateProfileRequest("  Student  ", "Bio"));

        var profile = ArgumentCaptor.forClass(UserProfile.class);
        verify(profiles).save(profile.capture());
        assertSame(account, profile.getValue().getUser());
        assertEquals("Student", response.displayName());
        assertEquals("Bio", response.bio());
        assertEquals("PRIVATE", response.profileVisibility());
    }

    @Test
    void savesVisibilityAndEmailPreferencesOnExistingProfile() {
        var profile = new UserProfile();
        when(profiles.findById(USER)).thenReturn(Optional.of(profile));

        var response = service.updateSettings(USER, new UpdateProfileSettingsRequest(" public ", true));

        verify(access).lockActive(USER);
        assertEquals(ProfileVisibility.PUBLIC, profile.getProfileVisibility());
        assertEquals("PUBLIC", response.profileVisibility());
        assertTrue(profile.isEmailNotificationsEnabled());
        assertTrue(response.emailNotificationsEnabled());
    }

    @Test
    void respectsProfileReadAuthorization() {
        var profile = new UserProfile();
        when(profiles.findById(USER)).thenReturn(Optional.of(profile));
        doThrow(new AccessDeniedException("Denied")).when(authorization).requireReadable(profile);

        assertThrows(AccessDeniedException.class, () -> service.getProfile(3L, USER));

        verify(access).requireActive(USER);
    }

    @Test
    void verifiesAnOpenEndedPendingAffiliationOnlyOnce() {
        var affiliation = pendingAffiliation();
        affiliation.setStartsAt(Instant.EPOCH);

        service.verifyAffiliation(AFFILIATION);

        assertEquals(AffiliationVerificationStatus.VERIFIED, affiliation.getVerificationStatus());
        assertThrows(BusinessConflictException.class, () -> service.verifyAffiliation(AFFILIATION));
    }

    @Test
    void refusesToVerifyAnEndedAffiliation() {
        var affiliation = pendingAffiliation();
        affiliation.setStartsAt(Instant.EPOCH);
        affiliation.setEndsAt(Instant.EPOCH.plusSeconds(60));

        assertThrows(BusinessConflictException.class, () -> service.verifyAffiliation(AFFILIATION));
        assertEquals(AffiliationVerificationStatus.PENDING, affiliation.getVerificationStatus());
    }

    private AcademicAffiliation pendingAffiliation() {
        var affiliation = new AcademicAffiliation();
        affiliation.setVerificationStatus(AffiliationVerificationStatus.PENDING);
        when(affiliations.findLockedByAffiliationId(AFFILIATION)).thenReturn(Optional.of(affiliation));
        return affiliation;
    }
}
