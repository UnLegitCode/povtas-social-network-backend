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
import static ru.unlegit.povtassocialnetwork.account.internal.CredentialsService.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

@RestController
@RequestMapping("/api")
@io.swagger.v3.oas.annotations.tags.Tag(name = "Credentials")
@RequiredArgsConstructor
public class CredentialsController {
    private final CredentialsService service;

    @PostMapping("/auth/forgot-password")
    @io.swagger.v3.oas.annotations.Operation(summary = "forgot password", description = "forgot password. Single-use email workflow.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void forgotPassword(
            @Valid @RequestBody EmailInput request) {
        service.forgotPassword(request);
    }

    @PostMapping("/auth/reset-password")
    @io.swagger.v3.oas.annotations.Operation(summary = "reset password", description = "reset password. Single-use email workflow.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(
            @Valid @RequestBody ResetInput request) {
        service.resetPassword(request);
    }

    @PostMapping("/auth/verify-email")
    @io.swagger.v3.oas.annotations.Operation(summary = "verify email", description = "verify email. Single-use email workflow.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verifyEmail(
            @Valid @RequestBody TokenInput request) {
        service.verifyEmail(request);
    }

    @PostMapping("/auth/resend-verification")
    @io.swagger.v3.oas.annotations.Operation(summary = "resend verification", description = "resend verification. Requires an active account.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resendVerification(
            @AuthenticationPrincipal AccountPrincipal actor) {
        service.resendVerification(actor.userId());
    }

    @PutMapping("/accounts/me/password")
    @io.swagger.v3.oas.annotations.Operation(summary = "change password", description = "change password. Requires an active account.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(
            @AuthenticationPrincipal AccountPrincipal actor,
            @Valid @RequestBody PasswordInput request) {
        service.changePassword(actor.userId(), request);
    }

    @GetMapping("/auth/sessions")
    @io.swagger.v3.oas.annotations.Operation(summary = "sessions", description = "sessions. Requires an active account.")
    public PagedModel<SessionInfo> sessions(
            @AuthenticationPrincipal AccountPrincipal actor,
            @Valid @ModelAttribute PageQuery page) {
        return service.sessions(actor.userId(), page);
    }

    @DeleteMapping("/auth/sessions/{sessionId}")
    @io.swagger.v3.oas.annotations.Operation(summary = "terminate session", description = "terminate session. Requires an active account.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void terminateSession(
            @AuthenticationPrincipal AccountPrincipal actor,
            @PathVariable UUID sessionId) {
        service.terminateSession(actor.userId(), sessionId);
    }

    @DeleteMapping("/accounts/me")
    @io.swagger.v3.oas.annotations.Operation(summary = "deactivate account", description = "deactivate account. Requires an active account.")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateAccount(
            @AuthenticationPrincipal AccountPrincipal actor,
            @Valid @RequestBody ConfirmInput request) {
        service.deactivateAccount(actor.userId(), request);
    }
}
