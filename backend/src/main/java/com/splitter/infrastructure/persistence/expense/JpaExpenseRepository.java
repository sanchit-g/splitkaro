package com.splitter.infrastructure.persistence.expense;

import com.splitter.application.ExpenseCursor;
import com.splitter.application.ExpenseVersionConflictException;
import com.splitter.application.port.ExpenseRepository;
import com.splitter.domain.ExpenseId;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.expense.Expense;
import com.splitter.domain.expense.ExpenseDetails;
import org.springframework.data.domain.Limit;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Fulfils the application's {@link ExpenseRepository} port with JPA. */
@Repository
class JpaExpenseRepository implements ExpenseRepository {

    private final ExpenseJpaRepository entities;

    JpaExpenseRepository(ExpenseJpaRepository entities) {
        this.entities = entities;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Expense> findInGroup(GroupId group, ExpenseId id) {
        return entities.findLive(group.value(), id.value()).map(ExpenseEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Expense> findPage(GroupId group, Optional<ExpenseCursor> after, int limit) {
        List<Long> ids = after
                .map(cursor -> entities.idsOlderThan(group.value(), cursor.createdAt(), cursor.id().value(),
                        Limit.of(limit)))
                .orElseGet(() -> entities.newestIds(group.value(), Limit.of(limit)));
        if (ids.isEmpty()) {
            return List.of();
        }

        Map<Long, ExpenseEntity> byId = entities.findAllWithShares(ids).stream()
                .collect(Collectors.toMap(ExpenseEntity::id, Function.identity()));
        // Back into the order the id query chose; the fetch query does not keep it.
        return ids.stream().map(byId::get).map(ExpenseEntity::toDomain).toList();
    }

    @Override
    @Transactional
    public Expense create(GroupId group, ExpenseDetails details, UserId createdBy, Instant at) {
        ExpenseEntity entity = ExpenseEntity.from(group, details, createdBy, at);
        // Saved before the shares are attached: their key includes the expense's id.
        entities.saveAndFlush(entity);
        entity.applyShares(details);
        return entities.saveAndFlush(entity).toDomain();
    }

    @Override
    @Transactional
    public Expense update(Expense expense) {
        ExpenseEntity entity = entities.findLive(expense.group().value(), expense.id().value())
                .orElseThrow(() -> new IllegalStateException("No live expense " + expense.id()));
        if (entity.version() != expense.version()) {
            throw new ExpenseVersionConflictException(expense.id());
        }

        entity.replaceDetails(expense.details(), expense.updatedAt());
        try {
            // Flushed here so that a concurrent save is caught now, as the exception the
            // port promises, rather than at commit as a persistence exception.
            return entities.saveAndFlush(entity).toDomain();
        } catch (ObjectOptimisticLockingFailureException e) {
            throw new ExpenseVersionConflictException(expense.id());
        }
    }

    @Override
    @Transactional
    public void delete(Expense expense, Instant at) {
        ExpenseEntity entity = entities.findLive(expense.group().value(), expense.id().value())
                .orElseThrow(() -> new IllegalStateException("No live expense " + expense.id()));
        entity.delete(at);
        entities.saveAndFlush(entity);
    }
}
