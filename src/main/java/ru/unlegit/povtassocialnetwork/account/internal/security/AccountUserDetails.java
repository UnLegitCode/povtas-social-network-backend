package ru.unlegit.povtassocialnetwork.account.internal.security;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.userdetails.User;
import ru.unlegit.povtassocialnetwork.account.AccountPrincipal;
import ru.unlegit.povtassocialnetwork.account.AccountStatus;
import ru.unlegit.povtassocialnetwork.account.UserAccount;

@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
final class AccountUserDetails extends User implements AccountPrincipal {
    Long userId;

    java.util.UUID sessionId;
    java.time.Instant expiresAt;

    @Override public java.util.UUID sessionId() { return sessionId; }
    @Override public java.time.Instant expiresAt() { return expiresAt; }

    AccountUserDetails(UserAccount account) {
        this(account, null, null);
    }

    AccountUserDetails(UserAccount account, java.util.UUID sessionId, java.time.Instant expiresAt) {
        super(account.getEmail(), account.getPasswordHash(), account.getAccountStatus() == AccountStatus.ACTIVE,
                true, true, true, AuthorityUtils.createAuthorityList("ROLE_USER"));
        this.sessionId = sessionId;
        this.expiresAt = expiresAt;
        this.userId = account.getUserId();
    }

    @Override
    public Long userId() {
        return userId;
    }
}
