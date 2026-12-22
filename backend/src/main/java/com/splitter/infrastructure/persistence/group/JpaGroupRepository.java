package com.splitter.infrastructure.persistence.group;

import com.splitter.application.AlreadyMemberException;
import com.splitter.application.port.GroupRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.group.Membership;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.ConstraintViolationException.ConstraintKind;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Fulfils the application's {@link GroupRepository} port with JPA. */
@Repository
class JpaGroupRepository implements GroupRepository {

    private final GroupJpaRepository entities;

    JpaGroupRepository(GroupJpaRepository entities) {
        this.entities = entities;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Group> findByIdForMember(GroupId id, UserId member) {
        return findByIdRegardlessOfMembership(id).filter(group -> group.isMember(member));
    }

    /**
     * Locks first, then reads. The order matters: the lock waits for whoever holds it to
     * commit, and only the read after it sees what they committed.
     */
    @Override
    @Transactional
    public Optional<Group> lockForMember(GroupId id, UserId member) {
        if (entities.lockById(id.value()).isEmpty()) {
            return Optional.empty();
        }
        return findByIdForMember(id, member);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Group> findByIdRegardlessOfMembership(GroupId id) {
        return entities.findByIdWithMembers(id.value()).map(GroupEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Group> findAllForMember(UserId member) {
        List<Long> ids = entities.groupIdsForMember(member.value());
        if (ids.isEmpty()) {
            return List.of();
        }
        return entities.findAllWithMembers(ids).stream().map(GroupEntity::toDomain).toList();
    }

    @Override
    @Transactional
    public Group create(GroupName name, UserId creator, Instant at) {
        GroupEntity entity = GroupEntity.from(name, creator);
        entities.saveAndFlush(entity);
        entity.addMember(creator, at);
        return entities.saveAndFlush(entity).toDomain();
    }

    @Override
    @Transactional
    public Group save(Group group) {
        GroupEntity entity = entities.findByIdWithMembers(group.id().value())
                .orElseThrow(() -> new IllegalStateException("No group with id " + group.id()));

        entity.rename(group.name());

        List<UserId> wanted = group.members().stream().map(Membership::user).toList();
        entity.removeMembersNotIn(wanted);

        List<UserId> present = entity.memberIds();
        group.members().stream()
                .filter(membership -> !present.contains(membership.user()))
                .forEach(membership -> entity.addMember(membership.user(), membership.joinedAt()));

        try {
            return entities.saveAndFlush(entity).toDomain();
        } catch (DataIntegrityViolationException e) {
            if (isDuplicate(e)) {
                throw new AlreadyMemberException(group.id(), e);
            }
            throw e;
        }
    }

    /** The only unique key a save can hit is the membership one; the group row already exists. */
    private static boolean isDuplicate(DataIntegrityViolationException e) {
        return e.getCause() instanceof ConstraintViolationException violation
                && violation.getKind() == ConstraintKind.UNIQUE;
    }
}
