package com.splitter.infrastructure.persistence.invite;

import com.splitter.application.port.InviteRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.invite.Invite;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/** Fulfils the application's {@link InviteRepository} port with JPA. */
@Repository
class JpaInviteRepository implements InviteRepository {

    private final InviteJpaRepository entities;

    JpaInviteRepository(InviteJpaRepository entities) {
        this.entities = entities;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Invite> findByGroup(GroupId group) {
        return entities.findByGroupId(group.value()).map(InviteEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Invite> findByTokenHash(String tokenHash) {
        return entities.findByTokenHash(tokenHash).map(InviteEntity::toDomain);
    }

    @Override
    @Transactional
    public Invite replaceForGroup(Invite invite) {
        // Updating the existing row rather than deleting and inserting keeps the unique key on
        // group_id satisfied at every moment, so rotating a link never collides with itself.
        InviteEntity entity = entities.findByGroupId(invite.group().value())
                .orElseGet(() -> InviteEntity.from(invite));
        entity.apply(invite);
        return entities.saveAndFlush(entity).toDomain();
    }

    @Override
    @Transactional
    public void deleteForGroup(GroupId group) {
        entities.deleteByGroupId(group.value());
    }
}
