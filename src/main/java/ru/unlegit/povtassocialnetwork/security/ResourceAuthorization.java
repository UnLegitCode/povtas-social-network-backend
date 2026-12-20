package ru.unlegit.povtassocialnetwork.security;

import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.function.Predicate;

public final class ResourceAuthorization {
    private ResourceAuthorization() {
    }

    public static <T> AuthorizationManager<T> rule(Predicate<T> allowed) {
        return (authentication, resource) -> new AuthorizationDecision(allowed.test(resource));
    }

    public static <T> T require(AuthorizationManager<T> policy, T resource) {
        policy.verify(SecurityContextHolder.getContext()::getAuthentication, resource);
        return resource;
    }
}
