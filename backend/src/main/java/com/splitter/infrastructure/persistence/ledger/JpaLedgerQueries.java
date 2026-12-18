package com.splitter.infrastructure.persistence.ledger;

import com.splitter.application.port.LedgerQueries;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.settlement.UserTotals;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Adds up a group's money in the database: four grouped sums, each an index range scan on
 * the group, returning a handful of rows however long the history.
 *
 * <p>Written in JPQL against entity names, so it reads both aggregates' tables without
 * depending on either aggregate's persistence classes. Deleted rows are left out here, in
 * one place, rather than by every caller.
 */
@Repository
class JpaLedgerQueries implements LedgerQueries {

    private static final String PAID = """
            select e.paidBy, sum(e.amountPaise) from ExpenseEntity e
            where e.groupId = :groupId and e.deletedAt is null
            group by e.paidBy""";

    private static final String OWED = """
            select s.key.userId, sum(s.sharePaise) from ExpenseShareEntity s join s.expense e
            where e.groupId = :groupId and e.deletedAt is null
            group by s.key.userId""";

    private static final String SENT = """
            select s.fromUser, sum(s.amountPaise) from SettlementEntity s
            where s.groupId = :groupId and s.deletedAt is null
            group by s.fromUser""";

    private static final String RECEIVED = """
            select s.toUser, sum(s.amountPaise) from SettlementEntity s
            where s.groupId = :groupId and s.deletedAt is null
            group by s.toUser""";

    private final EntityManager entityManager;

    JpaLedgerQueries(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserTotals> totalsFor(GroupId group) {
        Map<Long, long[]> sums = new LinkedHashMap<>(); // paid, owed, sent, received
        String[] queries = {PAID, OWED, SENT, RECEIVED};
        for (int column = 0; column < queries.length; column++) {
            List<Object[]> rows = entityManager.createQuery(queries[column], Object[].class)
                    .setParameter("groupId", group.value())
                    .getResultList();
            for (Object[] row : rows) {
                long user = ((Number) row[0]).longValue();
                sums.computeIfAbsent(user, ignored -> new long[4])[column] = ((Number) row[1]).longValue();
            }
        }
        return sums.entrySet().stream()
                .map(entry -> new UserTotals(UserId.of(entry.getKey()),
                        Money.ofPaise(entry.getValue()[0]), Money.ofPaise(entry.getValue()[1]),
                        Money.ofPaise(entry.getValue()[2]), Money.ofPaise(entry.getValue()[3])))
                .toList();
    }
}
