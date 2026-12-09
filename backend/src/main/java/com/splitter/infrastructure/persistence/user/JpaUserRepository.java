package com.splitter.infrastructure.persistence.user;

import com.splitter.application.port.UserRepository;
import com.splitter.domain.UserId;
import com.splitter.domain.user.ExternalIdentity;
import com.splitter.domain.user.User;
import com.splitter.domain.user.UserProfile;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/** Fulfils the application's {@link UserRepository} port with JPA. */
@Repository
class JpaUserRepository implements UserRepository {

    private final UserJpaRepository entities;

    JpaUserRepository(UserJpaRepository entities) {
        this.entities = entities;
    }

    @Override
    public Optional<User> findBy(ExternalIdentity identity) {
        return entities.findByProviderAndProviderSubject(identity.provider(), identity.subject())
                .map(UserEntity::toDomain);
    }

    @Override
    public Optional<User> findById(UserId id) {
        return entities.findById(id.value()).map(UserEntity::toDomain);
    }

    @Override
    public User create(ExternalIdentity identity, UserProfile profile) {
        return entities.save(UserEntity.from(identity, profile)).toDomain();
    }

    @Override
    public User updateProfile(UserId id, UserProfile profile) {
        UserEntity entity = entities.findById(id.value())
                .orElseThrow(() -> new IllegalStateException("No user with id " + id));
        entity.apply(profile);
        return entities.save(entity).toDomain();
    }
}
