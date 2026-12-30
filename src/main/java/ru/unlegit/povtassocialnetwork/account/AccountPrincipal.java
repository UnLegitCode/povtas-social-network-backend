package ru.unlegit.povtassocialnetwork.account;

public interface AccountPrincipal {
    Long userId();

    default java.util.UUID sessionId() { return null; }
    default java.time.Instant expiresAt() { return null; }
}
