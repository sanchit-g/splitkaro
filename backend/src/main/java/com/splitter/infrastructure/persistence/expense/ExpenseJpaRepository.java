package com.splitter.infrastructure.persistence.expense;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Every query here filters out deleted rows. Paging is done on ids first and the shares
 * fetched afterwards: a row limit on a query that also fetch-joins a collection would be
 * applied in memory, after loading the whole group.
 */
interface ExpenseJpaRepository extends JpaRepository<ExpenseEntity, Long> {

    @Query("""
            select e from ExpenseEntity e left join fetch e.shares
            where e.id = :id and e.groupId = :groupId and e.deletedAt is null""")
    Optional<ExpenseEntity> findLive(@Param("groupId") long groupId, @Param("id") long id);

    @Query("""
            select e.id from ExpenseEntity e
            where e.groupId = :groupId and e.deletedAt is null
            order by e.createdAt desc, e.id desc""")
    List<Long> newestIds(@Param("groupId") long groupId, Limit limit);

    /** The next page after a cursor: strictly older, or as old with a lower id. */
    @Query("""
            select e.id from ExpenseEntity e
            where e.groupId = :groupId and e.deletedAt is null
              and (e.createdAt < :createdAt or (e.createdAt = :createdAt and e.id < :id))
            order by e.createdAt desc, e.id desc""")
    List<Long> idsOlderThan(@Param("groupId") long groupId, @Param("createdAt") Instant createdAt,
                            @Param("id") long id, Limit limit);

    @Query("select distinct e from ExpenseEntity e left join fetch e.shares where e.id in :ids")
    List<ExpenseEntity> findAllWithShares(@Param("ids") Collection<Long> ids);
}
