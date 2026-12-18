package com.splitter.infrastructure.persistence.group;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

interface GroupJpaRepository extends JpaRepository<GroupEntity, Long> {

    /**
     * {@code SELECT … FOR UPDATE} on the group row alone. Deliberately no fetch join: the
     * lock is on the group, and locking every membership row too would widen it for nothing.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g.id from GroupEntity g where g.id = :id")
    Optional<Long> lockById(@Param("id") long id);

    @Query("select g from GroupEntity g left join fetch g.members where g.id = :id")
    Optional<GroupEntity> findByIdWithMembers(@Param("id") long id);

    /**
     * Ids first, so that the fetch below is free to load every member of each group. Filtering
     * and fetch-joining the same collection in one query would return only the rows that
     * matched the filter — here, the caller as the sole member of every group.
     */
    @Query("select m.key.groupId from MembershipEntity m where m.key.userId = :userId")
    List<Long> groupIdsForMember(@Param("userId") long userId);

    @Query("select distinct g from GroupEntity g left join fetch g.members where g.id in :ids order by g.name")
    List<GroupEntity> findAllWithMembers(@Param("ids") Collection<Long> ids);
}
