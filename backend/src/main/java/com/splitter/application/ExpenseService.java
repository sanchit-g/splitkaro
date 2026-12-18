package com.splitter.application;

import com.splitter.application.port.ActivityLog;
import com.splitter.application.port.ExpenseRepository;
import com.splitter.application.port.GroupRepository;
import com.splitter.domain.ExpenseId;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.activity.ActivityDetails.ExpenseAdded;
import com.splitter.domain.activity.ActivityDetails.ExpenseDeleted;
import com.splitter.domain.activity.ActivityDetails.ExpenseUpdated;
import com.splitter.domain.activity.ExpenseSummary;
import com.splitter.domain.expense.Expense;
import com.splitter.domain.expense.ExpenseDetails;
import com.splitter.domain.group.Group;
import com.splitter.domain.split.SplitCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/**
 * Recording, reading, replacing and deleting a group's expenses.
 *
 * <p>Every operation starts by fetching the group through the member-scoped read, so a
 * caller outside the group gets the same "not found" as for a group that does not exist.
 * Writes lock the group while they do it.
 * Any member may change any expense; the version check stops two of them overwriting each
 * other without knowing.
 */
@Service
public class ExpenseService {

    private final GroupRepository groups;
    private final ExpenseRepository expenses;
    private final SplitCalculator calculator;
    private final ActivityLog activity;
    private final Clock clock;

    ExpenseService(GroupRepository groups, ExpenseRepository expenses, SplitCalculator calculator,
                   ActivityLog activity, Clock clock) {
        this.groups = groups;
        this.expenses = expenses;
        this.calculator = calculator;
        this.activity = activity;
        this.clock = clock;
    }

    @Transactional
    public Expense add(GroupId groupId, UserId caller, ExpenseCommand command) {
        Group group = lockedGroupFor(groupId, caller);
        ExpenseDetails details = detailsFor(group, command);
        Expense created = expenses.create(group.id(), details, caller, now());
        activity.append(group.id(), caller, new ExpenseAdded(created.id(), ExpenseSummary.of(details)),
                created.createdAt());
        return created;
    }

    @Transactional(readOnly = true)
    public Page<Expense> list(GroupId groupId, UserId caller, Optional<PageCursor> after, int limit) {
        Page.requireValidLimit(limit);
        Group group = groupFor(groupId, caller);
        return Page.fromOneExtra(expenses.findPage(group.id(), after, limit + 1), limit,
                expense -> new PageCursor(expense.createdAt(), expense.id().value()));
    }

    @Transactional(readOnly = true)
    public Expense get(GroupId groupId, ExpenseId id, UserId caller) {
        return expenseFor(groupFor(groupId, caller), id);
    }

    /**
     * Replaces everything a person entered. The whole expense is sent rather than a patch,
     * because the parts depend on each other: a new amount means new shares.
     *
     * @param expectedVersion the version the caller read; anything else means they are
     *                        looking at a stale copy
     */
    @Transactional
    public Expense replace(GroupId groupId, ExpenseId id, UserId caller, long expectedVersion,
                           ExpenseCommand command) {
        Group group = lockedGroupFor(groupId, caller);
        Expense current = expenseFor(group, id);
        if (!current.isAtVersion(expectedVersion)) {
            throw new ExpenseVersionConflictException(id);
        }
        ExpenseDetails details = detailsFor(group, command);
        Expense updated = expenses.update(current.withDetails(details, now()));
        activity.append(group.id(), caller, ExpenseUpdated.between(id, current.details(), details),
                updated.updatedAt());
        return updated;
    }

    /** Soft: the expense is kept as history but no longer counts or shows. */
    @Transactional
    public void delete(GroupId groupId, ExpenseId id, UserId caller) {
        Group group = lockedGroupFor(groupId, caller);
        Expense expense = expenseFor(group, id);
        Instant now = now();
        expenses.delete(expense, now);
        activity.append(group.id(), caller, new ExpenseDeleted(id, ExpenseSummary.of(expense.details())), now);
    }

    private Group groupFor(GroupId id, UserId caller) {
        return groups.findByIdForMember(id, caller).orElseThrow(() -> new GroupNotFoundException(id));
    }

    /**
     * Writes take the group lock, so that changing the money in a group and changing who is
     * in it never interleave. See {@link GroupRepository#lockForMember}.
     */
    private Group lockedGroupFor(GroupId id, UserId caller) {
        return groups.lockForMember(id, caller).orElseThrow(() -> new GroupNotFoundException(id));
    }

    private Expense expenseFor(Group group, ExpenseId id) {
        return expenses.findInGroup(group.id(), id)
                .orElseThrow(() -> new ExpenseNotFoundException(group.id(), id));
    }

    /**
     * Splits the command and checks that everyone it touches is in the group. That check is
     * here rather than in {@link ExpenseDetails} because an expense does not know who is in
     * its group, and teaching it would tie two aggregates together.
     */
    private ExpenseDetails detailsFor(Group group, ExpenseCommand command) {
        ExpenseDetails details;
        try {
            details = ExpenseDetails.split(command.description(), command.amount(),
                    command.paidBy(), command.splitType(), command.inputs(), calculator);
        } catch (IllegalArgumentException e) {
            throw new InvalidSplitException(e);
        }
        details.involvedUsers().stream()
                .filter(user -> !group.isMember(user))
                .findFirst()
                .ifPresent(user -> {
                    throw new ParticipantNotInGroupException(group.id(), user);
                });
        return details;
    }

    /** Truncated to what a DATETIME(6) column holds, so what is returned equals what is stored. */
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
