package com.splitter.infrastructure.persistence.settlement;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/** Every query filters out deleted rows. No collections, so paging can load entities directly. */
interface SettlementJpaRepository extends JpaRepository<SettlementEntity, Long> {

    @Query("""
            select s from SettlementEntity s
            where s.id = :id and s.groupId = :groupId and s.deletedAt is null""")
    Optional<SettlementEntity> findLive(@Param("groupId") long groupId, @Param("id") long id);

    @Query("""
            select s from SettlementEntity s
            where s.groupId = :groupId and s.deletedAt is null
            order by s.createdAt desc, s.id desc""")
    List<SettlementEntity> newest(@Param("groupId") long groupId, Limit limit);

    @Query("""
            select s from SettlementEntity s
            where s.groupId = :groupId and s.deletedAt is null
              and (s.createdAt < :createdAt or (s.createdAt = :createdAt and s.id < :id))
            order by s.createdAt desc, s.id desc""")
    List<SettlementEntity> olderThan(@Param("groupId") long groupId, @Param("createdAt") Instant createdAt,
                                     @Param("id") long id, Limit limit);
}
