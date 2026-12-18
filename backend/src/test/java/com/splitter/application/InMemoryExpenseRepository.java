package com.splitter.application;

import com.splitter.application.port.ExpenseRepository;
import com.splitter.domain.ExpenseId;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.expense.Expense;
import com.splitter.domain.expense.ExpenseDetails;

import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** A working stand-in for the real repository, including soft delete and version checks. */
class InMemoryExpenseRepository implements ExpenseRepository {

    private static final Comparator<Expense> NEWEST_FIRST = Comparator
            .comparing(Expense::createdAt).reversed()
            .thenComparing(expense -> expense.id().value(), Comparator.reverseOrder());

    private final Map<Long, Expense> expensesById = new LinkedHashMap<>();
    private final Set<Long> deleted = new HashSet<>();
    private long nextId = 1;

    @Override
    public Optional<Expense> findInGroup(GroupId group, ExpenseId id) {
        return Optional.ofNullable(expensesById.get(id.value()))
                .filter(expense -> expense.group().equals(group))
                .filter(expense -> !deleted.contains(id.value()));
    }

    @Override
    public List<Expense> findPage(GroupId group, Optional<PageCursor> after, int limit) {
        return expensesById.values().stream()
                .filter(expense -> expense.group().equals(group))
                .filter(expense -> !deleted.contains(expense.id().value()))
                .filter(expense -> after.map(cursor -> isOlderThan(expense, cursor)).orElse(true))
                .sorted(NEWEST_FIRST)
                .limit(limit)
                .toList();
    }

    private static boolean isOlderThan(Expense expense, PageCursor cursor) {
        int byTime = expense.createdAt().compareTo(cursor.createdAt());
        return byTime < 0 || (byTime == 0 && expense.id().value() < cursor.id());
    }

    @Override
    public Expense create(GroupId group, ExpenseDetails details, UserId createdBy, Instant at) {
        Expense expense = new Expense(ExpenseId.of(nextId++), group, details, createdBy, at, at, 0);
        expensesById.put(expense.id().value(), expense);
        return expense;
    }

    @Override
    public Expense update(Expense expense) {
        Expense stored = expensesById.get(expense.id().value());
        if (stored == null || deleted.contains(expense.id().value())) {
            throw new IllegalStateException("No live expense with id " + expense.id());
        }
        if (stored.version() != expense.version()) {
            throw new ExpenseVersionConflictException(expense.id());
        }
        Expense saved = new Expense(expense.id(), expense.group(), expense.details(), expense.createdBy(),
                expense.createdAt(), expense.updatedAt(), expense.version() + 1);
        expensesById.put(saved.id().value(), saved);
        return saved;
    }

    @Override
    public void delete(Expense expense, Instant at) {
        deleted.add(expense.id().value());
    }

    /** Lets a test play the part of another user who saved in between. */
    void bumpVersion(ExpenseId id) {
        Expense stored = expensesById.get(id.value());
        expensesById.put(id.value(), new Expense(stored.id(), stored.group(), stored.details(),
                stored.createdBy(), stored.createdAt(), stored.updatedAt(), stored.version() + 1));
    }

    List<Expense> liveIn(GroupId group) {
        return expensesById.values().stream()
                .filter(expense -> expense.group().equals(group))
                .filter(expense -> !deleted.contains(expense.id().value()))
                .toList();
    }

    boolean isDeleted(ExpenseId id) {
        return deleted.contains(id.value());
    }
}
