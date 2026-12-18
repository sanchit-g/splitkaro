package com.splitter.domain.activity;

import com.splitter.domain.ExpenseId;
import com.splitter.domain.SettlementId;
import com.splitter.domain.UserId;
import com.splitter.domain.expense.ExpenseDetails;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.settlement.Payment;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What happened, with the facts that mattered at the time.
 *
 * <p><b>Sealed on purpose.</b> Split strategies are an open hierarchy: anyone may add one and
 * nothing needs to know them all. Activity types are the opposite. Everything that reads the
 * feed — the storage mapper, the API, the screen — must handle every type, so the set is
 * closed and every {@code switch} over it is exhaustive. Adding a type and forgetting to
 * handle it somewhere fails compilation instead of production.
 *
 * <p>The person who did it is not in here; that is {@link Activity#actor()}.
 */
public sealed interface ActivityDetails {

    ActivityType type();

    /** Everyone this entry names besides the actor, so a feed can look all names up at once. */
    Set<UserId> mentionedUsers();

    record GroupCreated(GroupName name) implements ActivityDetails {
        public GroupCreated {
            Objects.requireNonNull(name, "name must not be null");
        }

        public ActivityType type() {
            return ActivityType.GROUP_CREATED;
        }

        public Set<UserId> mentionedUsers() {
            return Set.of();
        }
    }

    record GroupRenamed(GroupName from, GroupName to) implements ActivityDetails {
        public GroupRenamed {
            Objects.requireNonNull(from, "from must not be null");
            Objects.requireNonNull(to, "to must not be null");
        }

        public ActivityType type() {
            return ActivityType.GROUP_RENAMED;
        }

        public Set<UserId> mentionedUsers() {
            return Set.of();
        }
    }

    /** The actor joined. */
    record MemberJoined() implements ActivityDetails {
        public ActivityType type() {
            return ActivityType.MEMBER_JOINED;
        }

        public Set<UserId> mentionedUsers() {
            return Set.of();
        }
    }

    /** The actor left. */
    record MemberLeft() implements ActivityDetails {
        public ActivityType type() {
            return ActivityType.MEMBER_LEFT;
        }

        public Set<UserId> mentionedUsers() {
            return Set.of();
        }
    }

    /** The actor (the group's creator) took {@code member} out. */
    record MemberRemoved(UserId member) implements ActivityDetails {
        public MemberRemoved {
            Objects.requireNonNull(member, "member must not be null");
        }

        public ActivityType type() {
            return ActivityType.MEMBER_REMOVED;
        }

        public Set<UserId> mentionedUsers() {
            return Set.of(member);
        }
    }

    record ExpenseAdded(ExpenseId expense, ExpenseSummary summary) implements ActivityDetails {
        public ExpenseAdded {
            Objects.requireNonNull(expense, "expense must not be null");
            Objects.requireNonNull(summary, "summary must not be null");
        }

        public ActivityType type() {
            return ActivityType.EXPENSE_ADDED;
        }

        public Set<UserId> mentionedUsers() {
            return Set.of(summary.paidBy());
        }
    }

    /**
     * An expense was replaced. Before and after are summaries; {@code sharesChanged} says
     * whether who owes what moved, which the summaries alone cannot show (the same ₹300 can
     * be split differently).
     */
    record ExpenseUpdated(ExpenseId expense, ExpenseSummary before, ExpenseSummary after, boolean sharesChanged)
            implements ActivityDetails {
        public ExpenseUpdated {
            Objects.requireNonNull(expense, "expense must not be null");
            Objects.requireNonNull(before, "before must not be null");
            Objects.requireNonNull(after, "after must not be null");
        }

        public static ExpenseUpdated between(ExpenseId expense, ExpenseDetails before, ExpenseDetails after) {
            return new ExpenseUpdated(expense, ExpenseSummary.of(before), ExpenseSummary.of(after),
                    !before.shares().equals(after.shares()));
        }

        public ActivityType type() {
            return ActivityType.EXPENSE_UPDATED;
        }

        public Set<UserId> mentionedUsers() {
            return Stream.of(before.paidBy(), after.paidBy()).collect(Collectors.toUnmodifiableSet());
        }
    }

    record ExpenseDeleted(ExpenseId expense, ExpenseSummary summary) implements ActivityDetails {
        public ExpenseDeleted {
            Objects.requireNonNull(expense, "expense must not be null");
            Objects.requireNonNull(summary, "summary must not be null");
        }

        public ActivityType type() {
            return ActivityType.EXPENSE_DELETED;
        }

        public Set<UserId> mentionedUsers() {
            return Set.of(summary.paidBy());
        }
    }

    record SettlementRecorded(SettlementId settlement, Payment payment) implements ActivityDetails {
        public SettlementRecorded {
            Objects.requireNonNull(settlement, "settlement must not be null");
            Objects.requireNonNull(payment, "payment must not be null");
        }

        public ActivityType type() {
            return ActivityType.SETTLEMENT_RECORDED;
        }

        public Set<UserId> mentionedUsers() {
            return Set.of(payment.from(), payment.to());
        }
    }

    record SettlementDeleted(SettlementId settlement, Payment payment) implements ActivityDetails {
        public SettlementDeleted {
            Objects.requireNonNull(settlement, "settlement must not be null");
            Objects.requireNonNull(payment, "payment must not be null");
        }

        public ActivityType type() {
            return ActivityType.SETTLEMENT_DELETED;
        }

        public Set<UserId> mentionedUsers() {
            return Set.of(payment.from(), payment.to());
        }
    }
}
