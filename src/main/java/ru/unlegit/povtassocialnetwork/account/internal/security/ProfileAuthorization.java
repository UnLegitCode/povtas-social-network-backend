package ru.unlegit.povtassocialnetwork.account.internal.security;

import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.stereotype.Component;
import ru.unlegit.povtassocialnetwork.account.AccountAccess;
import ru.unlegit.povtassocialnetwork.account.internal.model.ProfileVisibility;
import ru.unlegit.povtassocialnetwork.account.internal.model.UserProfile;
import ru.unlegit.povtassocialnetwork.security.ResourceAuthorization;

@Component
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ProfileAuthorization {
    AuthorizationManager<UserProfile> read;

    public ProfileAuthorization(AccountAccess accounts) {
        read = (authentication, profile) -> new AuthorizationDecision(
                profile.getProfileVisibility() == ProfileVisibility.PUBLIC
                || accounts.isActor(authentication.get(), profile.getUserId()));
    }

    public void requireReadable(UserProfile profile) {
        ResourceAuthorization.require(read, profile);
    }
}
