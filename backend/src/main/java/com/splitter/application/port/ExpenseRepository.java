package com.splitter.application.port;

import com.splitter.application.ExpenseCursor;
import com.splitter.domain.ExpenseId;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.expense.Expense;
import com.splitter.domain.expense.ExpenseDetails;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Storage for expenses, as the application needs it.
 *
 * <p>Deleted expenses are kept (they are money history) but no method here returns one.
 * There is deliberately no "including deleted" read, so forgetting to filter them out is
 * not a mistake anyone can make. Every read is also scoped to a group, so an expense id
 * from another group finds nothing.
 */
public interface ExpenseRepository {

    /** The live expense with this id in this group, or empty. */
    Optional<Expense> findInGroup(GroupId group, ExpenseId id);

    /**
     * Up to {@code limit} live expenses in this group, newest first, starting strictly after
     * {@code after} when it is given.
     */
    List<Expense> findPage(GroupId group, Optional<ExpenseCursor> after, int limit);

    /** Stores a new expense at version 0. */
    Expense create(GroupId group, ExpenseDetails details, UserId createdBy, Instant at);

    /**
     * Saves changed details and advances the version.
     *
     * @throws com.splitter.application.ExpenseVersionConflictException if someone else saved
     *         a change after {@code expense} was read
     */
    Expense update(Expense expense);

    /** Marks the expense deleted. It disappears from every read above. */
    void delete(Expense expense, Instant at);
}
