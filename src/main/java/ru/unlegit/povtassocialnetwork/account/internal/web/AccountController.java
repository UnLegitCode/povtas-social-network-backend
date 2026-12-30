package ru.unlegit.povtassocialnetwork.account.internal.web;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import ru.unlegit.povtassocialnetwork.account.AccountPrincipal;
import ru.unlegit.povtassocialnetwork.account.internal.dto.AcademicAffiliationResponse;
import ru.unlegit.povtassocialnetwork.account.internal.dto.AccountDetailsResponse;
import ru.unlegit.povtassocialnetwork.account.internal.dto.CreateAcademicAffiliationRequest;
import ru.unlegit.povtassocialnetwork.account.internal.dto.ProfileSettingsResponse;
import ru.unlegit.povtassocialnetwork.account.internal.dto.RegisterAccountRequest;
import ru.unlegit.povtassocialnetwork.account.internal.dto.UpdateProfileRequest;
import ru.unlegit.povtassocialnetwork.account.internal.dto.UpdateProfileSettingsRequest;
import ru.unlegit.povtassocialnetwork.account.internal.dto.UserProfileResponse;
import ru.unlegit.povtassocialnetwork.account.internal.service.AccountService;
import ru.unlegit.povtassocialnetwork.web.PageQuery;

@RestController
@Tag(name = "Accounts")
@RequestMapping("/api/accounts")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AccountController {
    ru.unlegit.povtassocialnetwork.support.ResponseReader reader;

    AccountService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountDetailsResponse register(@Valid @RequestBody RegisterAccountRequest request) {
        return service.register(request);
    }

    @GetMapping("/me")
    public AccountDetailsResponse ownAccount(@AuthenticationPrincipal(errorOnInvalidType = true) AccountPrincipal actor) {
        return service.getOwnAccount(actor.userId());
    }

    @GetMapping("/{userId}/profile")
    public UserProfileResponse profile(
            @AuthenticationPrincipal(errorOnInvalidType = true) AccountPrincipal actor,
            @PathVariable("userId") @Positive Long userId
    ) {
        return reader.one(UserProfileResponse.class, service.getProfile(actor.userId(), userId).userId(), actor.userId());
    }

    @PutMapping("/me/profile")
    public UserProfileResponse updateProfile(
            @AuthenticationPrincipal(errorOnInvalidType = true) AccountPrincipal actor,
            @Valid @RequestBody UpdateProfileRequest request
    ) {
        return reader.one(UserProfileResponse.class, service.updateProfile(actor.userId(), request).userId(), actor.userId());
    }

    @GetMapping("/me/settings")
    public ProfileSettingsResponse settings(@AuthenticationPrincipal(errorOnInvalidType = true) AccountPrincipal actor) {
        return service.getOwnSettings(actor.userId());
    }

    @PutMapping("/me/settings")
    public ProfileSettingsResponse updateSettings(
            @AuthenticationPrincipal(errorOnInvalidType = true) AccountPrincipal actor,
            @Valid @RequestBody UpdateProfileSettingsRequest request
    ) {
        return service.updateSettings(actor.userId(), request);
    }

    @PostMapping("/me/affiliations")
    @ResponseStatus(HttpStatus.CREATED)
    public AcademicAffiliationResponse submitAffiliation(
            @AuthenticationPrincipal(errorOnInvalidType = true) AccountPrincipal actor,
            @Valid @RequestBody CreateAcademicAffiliationRequest request
    ) {
        return service.submitAffiliation(actor.userId(), request);
    }

    @GetMapping("/me/affiliations")
    public PagedModel<AcademicAffiliationResponse> affiliations(
            @AuthenticationPrincipal(errorOnInvalidType = true) AccountPrincipal actor,
            @Valid @ModelAttribute PageQuery page
    ) {
        return new PagedModel<>(service.getOwnAffiliations(actor.userId(), page.ordered("affiliationId")));
    }

    @PostMapping("/affiliations/{affiliationId}/verification")
    public AcademicAffiliationResponse verifyAffiliation(@PathVariable("affiliationId") @Positive Long affiliationId) {
        return service.verifyAffiliation(affiliationId);
    }

    @PostMapping("/me/affiliations/{affiliationId}/end")
    public AcademicAffiliationResponse endAffiliation(
            @AuthenticationPrincipal(errorOnInvalidType = true) AccountPrincipal actor,
            @PathVariable("affiliationId") @Positive Long affiliationId
    ) {
        return service.endAffiliation(actor.userId(), affiliationId);
    }
}
