package ru.unlegit.povtassocialnetwork.account.internal;

import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import ru.unlegit.povtassocialnetwork.support.*;
import ru.unlegit.povtassocialnetwork.web.PageQuery;
import ru.unlegit.povtassocialnetwork.account.internal.dto.*;
import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;
import ru.unlegit.povtassocialnetwork.support.ResponseReader.Query;
import java.util.Map;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
@Transactional
public class CredentialsService {
    private final ResponseReader reader;
    private final ru.unlegit.povtassocialnetwork.support.SqlOperations db;
    private final org.springframework.context.ApplicationEventPublisher events;
    private final org.springframework.security.crypto.password.PasswordEncoder encoder;
    private final java.security.SecureRandom random = new java.security.SecureRandom();

    public record SessionInfo(UUID sessionId, Instant expiresAt) {}
    public record EmailInput(@Email @NotBlank @Size(max=255) String email) {}
    public record MailCode(String email, String purpose, String token) {
        @Override public String toString() { return "[redacted]"; }
    }
    public record PasswordInput(@NotBlank String currentPassword, @NotBlank @Size(min=8, max=512) String newPassword) {
        @Override public String toString() { return "[redacted]"; }
    }
    public record TokenInput(@NotBlank @Size(max=512) String token) {
        @Override public String toString() { return "[redacted]"; }
    }
    public record ConfirmInput(@NotBlank String password) {
        @Override public String toString() { return "[redacted]"; }
    }
    public record ResetInput(@NotBlank @Size(max=512) String token, @NotBlank @Size(min=8, max=512) String newPassword) {
        @Override public String toString() { return "[redacted]"; }
    }

    public void forgotPassword(EmailInput request) {
        String email = request.email().strip().toLowerCase(java.util.Locale.ROOT);
        limit("reset:"+email);
        db.rows("select user_id from user_account where lower(email)=? and account_status='ACTIVE' for update", email)
                .forEach(row -> issue((long) row.get("user_id"), email, "RESET"));
    }

    public void resetPassword(ResetInput request) {
        long user = consume(request.token(), "RESET");
        password(user, request.newPassword());
    }

    public void verifyEmail(TokenInput request) {
        long user = consume(request.token(), "VERIFY");
        db.change("update user_account set email_verified_at=now() where user_id=?", user);
    }

    public void resendVerification(long viewer) {
        limit("verify:"+viewer);
        requestVerification(viewer);
    }

    public void changePassword(long viewer, PasswordInput request) {
        authenticate(viewer, request.currentPassword());
        password(viewer, request.newPassword());
    }

    @Transactional(readOnly = true)
    public PagedModel<SessionInfo> sessions(long viewer, PageQuery page) {
        var query = new Query(viewer, "jsonb_build_object('sessionId',session_id,'expiresAt',expires_at)",
                "refresh_session where user_id=:viewer and expires_at>now()", "session_id", "expires_at desc")
                .sort(page.sort(), Map.of("expiresAt","expires_at"));
        return reader.page(SessionInfo.class, query, page.toPageable("sessionId"));
    }

    public void terminateSession(long viewer, UUID sessionId) {
        if (db.change("delete from refresh_session where session_id=? and user_id=?", sessionId, viewer)==0) throw new NoSuchElementException();
    }

    public void deactivateAccount(long viewer, ConfirmInput request) {
        authenticate(viewer, request.password());
        if (db.scalar(Boolean.class, """
                select exists(select from membership where user_id=? and member_role='OWNER' and member_status='ACTIVE')
                    or exists(select from project_member where user_id=? and project_role='LEAD')
                """, viewer, viewer)) throw new BusinessConflictException("Community owners and project leads must retain their accounts");
        db.change("delete from refresh_session where user_id=?", viewer);
        db.change("delete from account_token where user_id=?", viewer);
        db.change("delete from event_participant where user_id=?", viewer);
        db.change("delete from post_bookmark where user_id=?", viewer);
        db.change("delete from user_topic where user_id=?", viewer);
        db.change("update membership set member_status='ENDED',ended_at=now() where user_id=? and member_status='ACTIVE'", viewer);
        db.change("update mentor_profile set accepts_requests=false,consultation_description=null where user_id=?", viewer);
        db.change("update user_profile set display_name='Deleted',avatar_key=null,bio=null,university=null,department=null,profile_visibility='PRIVATE' where user_id=?", viewer);
        db.change("update user_account set account_status='DISABLED',email=?,password_hash=?,email_verified_at=null where user_id=?",
                UUID.randomUUID()+"@deleted.invalid", encoder.encode(UUID.randomUUID().toString()), viewer);
    }

    private void authenticate(long user, String password) {
        String hash = db.scalar(String.class, "select password_hash from user_account where user_id=? for update", user);
        if (!encoder.matches(password, hash)) throw new AccessDeniedException("Incorrect password");
    }

    private void password(long user, String value) {
        db.change("update user_account set password_hash=? where user_id=?", encoder.encode(value), user);
        db.change("delete from refresh_session where user_id=?", user);
        db.change("delete from account_token where user_id=? and purpose='RESET'", user);
    }

    private void limit(String key) {
        db.change("delete from request_limit where next_at<now()");
        if (db.change("insert into request_limit values (?,now()+interval '1 minute') on conflict do nothing", digest(key))==0) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }
    }

    public void requestVerification(long user) {
        db.rows("select email from user_account where user_id=? and email_verified_at is null and account_status='ACTIVE' for update", user)
                .forEach(row -> issue(user, (String) row.get("email"), "VERIFY"));
    }

    private void issue(long user, String email, String purpose) {
        var bytes = new byte[32];
        random.nextBytes(bytes);
        String token = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        db.change("""
                insert into account_token(token_hash,user_id,purpose,expires_at) values (?,?,?,now()+interval '30 minutes')
                on conflict(user_id,purpose) do update set token_hash=excluded.token_hash,expires_at=excluded.expires_at
                """, digest(token), user, purpose);
        events.publishEvent(new MailCode(email, purpose, token));
    }

    private long consume(String token, String purpose) {
        byte[] hash = digest(token);
        var rows = db.rows("""
                select user_id from user_account join account_token using(user_id)
                where token_hash=? and purpose=? and account_status='ACTIVE' for update of user_account
                """, hash, purpose);
        if (rows.isEmpty() || db.change("delete from account_token where token_hash=? and purpose=? and expires_at>clock_timestamp()",
                hash, purpose)!=1) throw new IllegalArgumentException("Invalid token");
        return (long) rows.getFirst().get("user_id");
    }

    private byte[] digest(String text) {
        try {
            return java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
