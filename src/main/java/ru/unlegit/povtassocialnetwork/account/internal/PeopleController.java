package ru.unlegit.povtassocialnetwork.account.internal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import ru.unlegit.povtassocialnetwork.account.AccountPrincipal;
import ru.unlegit.povtassocialnetwork.support.*;
import ru.unlegit.povtassocialnetwork.web.PageQuery;
import ru.unlegit.povtassocialnetwork.account.internal.dto.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.*;
import static ru.unlegit.povtassocialnetwork.account.internal.PeopleService.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@RestController
@RequestMapping("/api")
@io.swagger.v3.oas.annotations.tags.Tag(name = "People")
@RequiredArgsConstructor
public class PeopleController {
    private final PeopleService service;

    @GetMapping("/accounts")
    @io.swagger.v3.oas.annotations.Operation(summary = "find people", description = "find people. Requires an active account.")
    public PagedModel<UserProfileResponse> findPeople(
            @AuthenticationPrincipal AccountPrincipal actor,
            @Valid @ModelAttribute PeopleFilter request,
            @Valid @ModelAttribute PageQuery page) {
        return service.findPeople(actor.userId(), request, page);
    }

    @GetMapping("/accounts/me/profile")
    @io.swagger.v3.oas.annotations.Operation(summary = "own profile", description = "own profile. Requires an active account.")
    public UserProfileResponse ownProfile(
            @AuthenticationPrincipal AccountPrincipal actor) {
        return service.ownProfile(actor.userId());
    }

    @GetMapping("/accounts/{userId}/topics")
    @io.swagger.v3.oas.annotations.Operation(summary = "user topics", description = "user topics. Requires an active account.")
    public PagedModel<Interest> userTopics(
            @AuthenticationPrincipal AccountPrincipal actor,
            @PathVariable @Positive long userId,
            @Valid @ModelAttribute PageQuery page) {
        return service.userTopics(actor.userId(), userId, page);
    }

    @GetMapping("/accounts/{userId}/affiliations")
    @io.swagger.v3.oas.annotations.Operation(summary = "user affiliations", description = "user affiliations. Requires an active account.")
    public PagedModel<AcademicAffiliationResponse> userAffiliations(
            @AuthenticationPrincipal AccountPrincipal actor,
            @PathVariable @Positive long userId,
            @Valid @ModelAttribute PageQuery page) {
        return service.userAffiliations(actor.userId(), userId, page);
    }
}
