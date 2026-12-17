package com.splitter.infrastructure.persistence.user;

import com.splitter.application.port.UserDirectory;
import com.splitter.domain.UserId;
import com.splitter.domain.user.User;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

/** Fulfils the application's {@link UserDirectory} port with JPA. */
@Repository
class JpaUserDirectory implements UserDirectory {

    private final UserJpaRepository entities;

    JpaUserDirectory(UserJpaRepository entities) {
        this.entities = entities;
    }

    @Override
    @Transactional(readOnly = true)
    public List<User> findAllByIds(Collection<UserId> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        List<Long> rawIds = ids.stream().map(UserId::value).toList();
        return entities.findAllById(rawIds).stream().map(UserEntity::toDomain).toList();
    }
}
