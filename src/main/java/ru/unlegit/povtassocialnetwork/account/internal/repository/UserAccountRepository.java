package ru.unlegit.povtassocialnetwork.account.internal.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import ru.unlegit.povtassocialnetwork.account.UserAccount;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByEmail(String email);

    Optional<UserAccount> findByEmailIgnoreCase(String email);

    boolean existsByEmail(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UserAccount> findLockedByUserId(Long userId);

    boolean existsByEmailIgnoreCase(String email);
}
