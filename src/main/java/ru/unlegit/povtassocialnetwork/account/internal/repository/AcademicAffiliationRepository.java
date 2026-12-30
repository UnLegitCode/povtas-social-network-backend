package ru.unlegit.povtassocialnetwork.account.internal.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;
import ru.unlegit.povtassocialnetwork.account.internal.model.AcademicAffiliation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcademicAffiliationRepository extends JpaRepository<AcademicAffiliation, Long> {
    Page<AcademicAffiliation> findByUser_UserId(Long userId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AcademicAffiliation> findLockedByAffiliationId(Long affiliationId);
}
