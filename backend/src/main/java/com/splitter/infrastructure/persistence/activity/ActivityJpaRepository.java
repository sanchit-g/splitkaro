package com.splitter.infrastructure.persistence.activity;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

/**
 * Newest first by {@code (created_at, id)}, which {@code idx_activity_group_created} serves.
 * A single group is the special case of a one-element list.
 */
interface ActivityJpaRepository extends JpaRepository<ActivityEntity, Long> {

    @Query("""
            select a from ActivityEntity a
            where a.groupId in :groupIds
            order by a.createdAt desc, a.id desc""")
    List<ActivityEntity> newest(@Param("groupIds") Collection<Long> groupIds, Limit limit);

    @Query("""
            select a from ActivityEntity a
            where a.groupId in :groupIds
              and (a.createdAt < :createdAt or (a.createdAt = :createdAt and a.id < :id))
            order by a.createdAt desc, a.id desc""")
    List<ActivityEntity> olderThan(@Param("groupIds") Collection<Long> groupIds,
                                   @Param("createdAt") Instant createdAt, @Param("id") long id, Limit limit);
}
