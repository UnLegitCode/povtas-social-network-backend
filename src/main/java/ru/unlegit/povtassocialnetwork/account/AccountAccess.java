package ru.unlegit.povtassocialnetwork.account;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.unlegit.povtassocialnetwork.account.internal.repository.UserAccountRepository;
import ru.unlegit.povtassocialnetwork.security.ResourceAuthorization;

import java.util.NoSuchElementException;

@Service("accountAccess")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AccountAccess {
    private static final AuthorizationManager<UserAccount> ACTIVE_ACCOUNT =
            ResourceAuthorization.rule(account -> account.getAccountStatus() == AccountStatus.ACTIVE);

    UserAccountRepository accounts;

    public boolean isActor(Authentication authentication, Long userId) {
        return userId != null && authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof AccountPrincipal principal
                && userId.equals(principal.userId());
    }

    public void requireCurrentUser(Long userId) {
        ResourceAuthorization.require(
                (authentication, id) -> new AuthorizationDecision(isActor(authentication.get(), id)), userId);
    }

    public UserAccount requireActive(Long userId) {
        UserAccount account = accounts.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("Account not found"));
        return ResourceAuthorization.require(ACTIVE_ACCOUNT, account);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public UserAccount lockActive(Long userId) {
        UserAccount account = accounts.findLockedByUserId(userId)
                .orElseThrow(() -> new NoSuchElementException("Account not found"));
        return ResourceAuthorization.require(ACTIVE_ACCOUNT, account);
    }
}
