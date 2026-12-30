package ru.unlegit.povtassocialnetwork.account.internal.model;

import ru.unlegit.povtassocialnetwork.account.UserAccount;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "user_profile")
@FieldDefaults(level = AccessLevel.PRIVATE)
public class UserProfile {
    @Id
    @Setter(AccessLevel.NONE)
    @Column(name = "user_id", nullable = false)
    Long userId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    UserAccount user;

    @Column(name = "display_name", nullable = false)
    String displayName;

    @Column(name = "bio", columnDefinition = "text")
    String bio;

    @Enumerated(EnumType.STRING)
    @Column(name = "profile_visibility", nullable = false)
    ProfileVisibility profileVisibility;

    @Column(name = "email_notifications_enabled", nullable = false)
    boolean emailNotificationsEnabled;

    String university;
    String department;
}
