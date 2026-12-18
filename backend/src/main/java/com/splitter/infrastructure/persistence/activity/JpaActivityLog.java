package com.splitter.infrastructure.persistence.activity;

import com.splitter.application.PageCursor;
import com.splitter.application.port.ActivityLog;
import com.splitter.application.port.ActivityQueries;
import com.splitter.domain.ActivityId;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.activity.Activity;
import com.splitter.domain.activity.ActivityDetails;
import com.splitter.infrastructure.persistence.activity.ActivityJsonMapper.Stored;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Fulfils both activity ports with JPA: one table, two roles.
 *
 * <p>{@link #append} is {@code MANDATORY}: called outside a transaction it fails instead of
 * quietly committing on its own, which is exactly the bug the same-transaction rule exists
 * to prevent.
 */
@Repository
class JpaActivityLog implements ActivityLog, ActivityQueries {

    private final ActivityJpaRepository entities;

    JpaActivityLog(ActivityJpaRepository entities) {
        this.entities = entities;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Activity append(GroupId group, UserId actor, ActivityDetails details, Instant at) {
        Stored stored = ActivityJsonMapper.toStored(details);
        ActivityEntity saved = entities.save(new ActivityEntity(group.value(), actor.value(), stored.type(),
                stored.subjectId(), stored.details(), at));
        return new Activity(ActivityId.of(saved.id()), group, actor, details, at);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Activity> findPage(GroupId group, Optional<PageCursor> after, int limit) {
        return findPageAcross(List.of(group), after, limit);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Activity> findPageAcross(Collection<GroupId> groups, Optional<PageCursor> after, int limit) {
        if (groups.isEmpty()) {
            return List.of();
        }
        List<Long> ids = groups.stream().map(GroupId::value).toList();
        List<ActivityEntity> found = after
                .map(cursor -> entities.olderThan(ids, cursor.createdAt(), cursor.id(), Limit.of(limit)))
                .orElseGet(() -> entities.newest(ids, Limit.of(limit)));
        return found.stream().map(JpaActivityLog::toDomain).toList();
    }

    private static Activity toDomain(ActivityEntity entity) {
        return new Activity(ActivityId.of(entity.id()), GroupId.of(entity.groupId()), UserId.of(entity.actorId()),
                ActivityJsonMapper.fromStored(entity.type(), entity.subjectId(), entity.details()),
                entity.createdAt());
    }
}
