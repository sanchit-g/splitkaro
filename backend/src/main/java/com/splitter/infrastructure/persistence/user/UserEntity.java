package com.splitter.infrastructure.persistence.user;

import com.splitter.domain.UserId;
import com.splitter.domain.user.AuthProvider;
import com.splitter.domain.user.ExternalIdentity;
import com.splitter.domain.user.User;
import com.splitter.domain.user.UserProfile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.Instant;

/** How a user is stored. Kept apart from the domain {@link User} so JPA never leaks upwards. */
@Entity
@Table(name = "users")
class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AuthProvider provider;

    @Column(name = "provider_subject", nullable = false)
    private String providerSubject;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, length = 320)
    private String email;

    @Column(name = "avatar_url", length = 1024)
    private String avatarUrl;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserEntity() {
        // for JPA
    }

    static UserEntity from(ExternalIdentity identity, UserProfile profile) {
        UserEntity entity = new UserEntity();
        entity.provider = identity.provider();
        entity.providerSubject = identity.subject();
        entity.apply(profile);
        return entity;
    }

    void apply(UserProfile profile) {
        this.name = profile.name();
        this.email = profile.email();
        this.avatarUrl = profile.avatarUrl();
    }

    User toDomain() {
        return new User(
                UserId.of(id),
                new ExternalIdentity(provider, providerSubject),
                new UserProfile(name, email, avatarUrl));
    }

    @PrePersist
    void onInsert() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
