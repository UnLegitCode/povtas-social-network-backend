package ru.unlegit.povtassocialnetwork.account.internal.model;

import ru.unlegit.povtassocialnetwork.account.UserAccount;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "academic_affiliation")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class AcademicAffiliation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Setter(AccessLevel.NONE)
    @Column(name = "affiliation_id", nullable = false)
    Long affiliationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    UserAccount user;

    @Column(name = "academic_role", nullable = false)
    String academicRole;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false)
    AffiliationVerificationStatus verificationStatus;

    @Column(name = "starts_at", nullable = false)
    Instant startsAt;

    @Column(name = "ends_at")
    Instant endsAt;
}
