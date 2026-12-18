package com.splitter.application;

import com.splitter.application.port.ExpenseRepository;
import com.splitter.application.port.GroupRepository;
import com.splitter.domain.ExpenseId;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.expense.Expense;
import com.splitter.domain.expense.ExpenseDetails;
import com.splitter.domain.group.Group;
import com.splitter.domain.split.SplitCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

/**
 * Recording, reading, replacing and deleting a group's expenses.
 *
 * <p>Every operation starts by fetching the group through the member-scoped read, so a
 * caller outside the group gets the same "not found" as for a group that does not exist.
 * Any member may change any expense; the version check stops two of them overwriting each
 * other without knowing.
 */
@Service
public class ExpenseService {

    private final GroupRepository groups;
    private final ExpenseRepository expenses;
    private final SplitCalculator calculator;
    private final Clock clock;

    ExpenseService(GroupRepository groups, ExpenseRepository expenses, SplitCalculator calculator, Clock clock) {
        this.groups = groups;
        this.expenses = expenses;
        this.calculator = calculator;
        this.clock = clock;
    }

    @Transactional
    public Expense add(GroupId groupId, UserId caller, ExpenseCommand command) {
        Group group = groupFor(groupId, caller);
        ExpenseDetails details = detailsFor(group, command);
        return expenses.create(group.id(), details, caller, now());
    }

    @Transactional(readOnly = true)
    public ExpensePage list(GroupId groupId, UserId caller, Optional<ExpenseCursor> after, int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("A page must hold at least one expense, but limit was " + limit);
        }
        Group group = groupFor(groupId, caller);

        // One more than asked for: if it comes back, there is another page.
        List<Expense> found = expenses.findPage(group.id(), after, limit + 1);
        if (found.size() <= limit) {
            return new ExpensePage(found, Optional.empty());
        }
        List<Expense> page = found.subList(0, limit);
        Expense last = page.getLast();
        return new ExpensePage(page, Optional.of(new ExpenseCursor(last.createdAt(), last.id())));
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
        Group group = groupFor(groupId, caller);
        Expense current = expenseFor(group, id);
        if (!current.isAtVersion(expectedVersion)) {
            throw new ExpenseVersionConflictException(id);
        }
        ExpenseDetails details = detailsFor(group, command);
        return expenses.update(current.withDetails(details, now()));
    }

    /** Soft: the expense is kept as history but no longer counts or shows. */
    @Transactional
    public void delete(GroupId groupId, ExpenseId id, UserId caller) {
        Group group = groupFor(groupId, caller);
        expenses.delete(expenseFor(group, id), now());
    }

    private Group groupFor(GroupId id, UserId caller) {
        return groups.findByIdForMember(id, caller).orElseThrow(() -> new GroupNotFoundException(id));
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
