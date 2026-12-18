package com.splitter.application;

import com.splitter.domain.activity.ActivityDetails;
import com.splitter.domain.activity.ActivityType;
import com.splitter.domain.activity.ExpenseSummary;
import com.splitter.domain.ExpenseId;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.expense.Description;
import com.splitter.domain.expense.Expense;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.split.Share;
import com.splitter.domain.split.SplitCalculator;
import com.splitter.domain.split.SplitInput;
import com.splitter.domain.split.SplitType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExpenseServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");
    private static final UserId ALICE = UserId.of(1);
    private static final UserId BOB = UserId.of(2);
    private static final UserId MALLORY = UserId.of(9);

    private InMemoryGroupRepository groups;
    private InMemoryExpenseRepository expenses;
    private MutableClock clock;
    private InMemoryActivityLog activity;
    private ExpenseService service;
    private GroupId trip;

    @BeforeEach
    void setUp() {
        groups = new InMemoryGroupRepository();
        expenses = new InMemoryExpenseRepository();
        clock = new MutableClock(NOW);
        activity = new InMemoryActivityLog();
        service = new ExpenseService(groups, expenses, SplitCalculator.withDefaults(), activity, clock);

        Group group = groups.create(GroupName.of("Goa Trip"), ALICE, NOW);
        groups.save(group.withMember(BOB, NOW));
        trip = group.id();
    }

    private static ExpenseCommand dinnerSplitEqually(String amount) {
        return new ExpenseCommand(Description.of("Dinner"), Money.ofRupees(amount), ALICE,
                SplitType.EQUAL, List.of(SplitInput.of(ALICE), SplitInput.of(BOB)));
    }

    @Nested
    @DisplayName("adding")
    class Adding {

        @Test
        @DisplayName("works out the shares and records who added it and when")
        void splitsAndStamps() {
            Expense expense = service.add(trip, BOB, dinnerSplitEqually("100.01"));

            assertThat(expense.details().shares()).extracting(Share::amount)
                    .containsExactly(Money.ofPaise(5001), Money.ofPaise(5000));
            assertThat(expense.createdBy()).isEqualTo(BOB);
            assertThat(expense.createdAt()).isEqualTo(NOW);
            assertThat(expense.version()).isZero();
        }

        @Test
        @DisplayName("a caller outside the group is told the group does not exist")
        void outsiderGetsGroupNotFound() {
            assertThatThrownBy(() -> service.add(trip, MALLORY, dinnerSplitEqually("100.00")))
                    .isInstanceOf(GroupNotFoundException.class);
        }

        @Test
        @DisplayName("a participant outside the group is refused")
        void participantMustBeAMember() {
            ExpenseCommand command = new ExpenseCommand(Description.of("Dinner"), Money.ofRupees("100.00"),
                    ALICE, SplitType.EQUAL, List.of(SplitInput.of(ALICE), SplitInput.of(MALLORY)));

            assertThatThrownBy(() -> service.add(trip, ALICE, command))
                    .isInstanceOf(ParticipantNotInGroupException.class)
                    .hasMessageContaining("user#9");
        }

        @Test
        @DisplayName("a payer outside the group is refused, even if not a participant")
        void payerMustBeAMember() {
            ExpenseCommand command = new ExpenseCommand(Description.of("Dinner"), Money.ofRupees("100.00"),
                    MALLORY, SplitType.EQUAL, List.of(SplitInput.of(ALICE), SplitInput.of(BOB)));

            assertThatThrownBy(() -> service.add(trip, ALICE, command))
                    .isInstanceOf(ParticipantNotInGroupException.class);
        }

        @Test
        @DisplayName("inputs that do not suit the split type are rejected, saying why")
        void invalidSplitIsIllegalArgument() {
            ExpenseCommand command = new ExpenseCommand(Description.of("Dinner"), Money.ofRupees("100.00"),
                    ALICE, SplitType.PERCENTAGE, List.of(SplitInput.of(ALICE, 60), SplitInput.of(BOB, 30)));

            assertThatThrownBy(() -> service.add(trip, ALICE, command))
                    .isInstanceOf(InvalidSplitException.class)
                    .hasMessageContaining("add up to 100");
        }

        @Test
        @DisplayName("time is cut to microseconds, which is what the database keeps")
        void truncatesToMicros() {
            clock.set(Instant.parse("2026-03-01T10:00:00.123456789Z"));

            Expense expense = service.add(trip, ALICE, dinnerSplitEqually("10.00"));

            assertThat(expense.createdAt()).isEqualTo(Instant.parse("2026-03-01T10:00:00.123456Z"));
        }
    }

    @Nested
    @DisplayName("reading")
    class Reading {

        @Test
        @DisplayName("an expense from another group is not found through this one")
        void scopedToTheGroup() {
            Group other = groups.create(GroupName.of("Flat"), ALICE, NOW);
            Expense elsewhere = service.add(other.id(), ALICE, new ExpenseCommand(Description.of("Rent"),
                    Money.ofRupees("10.00"), ALICE, SplitType.EQUAL, List.of(SplitInput.of(ALICE))));

            assertThatThrownBy(() -> service.get(trip, elsewhere.id(), ALICE))
                    .isInstanceOf(ExpenseNotFoundException.class);
        }

        @Test
        @DisplayName("an outsider gets group-not-found, not expense-not-found")
        void outsiderCannotTellWhetherTheExpenseExists() {
            Expense expense = service.add(trip, ALICE, dinnerSplitEqually("10.00"));

            assertThatThrownBy(() -> service.get(trip, expense.id(), MALLORY))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("listing")
    class Listing {

        private List<Expense> addFive() {
            return java.util.stream.IntStream.range(0, 5).mapToObj(i -> {
                clock.set(NOW.plusSeconds(i));
                return service.add(trip, ALICE, dinnerSplitEqually("10.00"));
            }).toList();
        }

        @Test
        @DisplayName("pages run newest first and the cursor picks up exactly where the last page ended")
        void pagesWithoutGapsOrRepeats() {
            List<Expense> added = addFive();

            Page<Expense> first = service.list(trip, ALICE, Optional.empty(), 2);
            Page<Expense> second = service.list(trip, ALICE, first.next(), 2);
            Page<Expense> third = service.list(trip, ALICE, second.next(), 2);

            assertThat(first.items()).containsExactly(added.get(4), added.get(3));
            assertThat(second.items()).containsExactly(added.get(2), added.get(1));
            assertThat(third.items()).containsExactly(added.get(0));
            assertThat(third.next()).isEmpty();
        }

        @Test
        @DisplayName("an expense added mid-scroll does not shift the pages already being read")
        void stableUnderInserts() {
            List<Expense> added = addFive();
            Page<Expense> first = service.list(trip, ALICE, Optional.empty(), 2);

            clock.set(NOW.plusSeconds(100));
            service.add(trip, BOB, dinnerSplitEqually("99.00"));

            assertThat(service.list(trip, ALICE, first.next(), 2).items())
                    .containsExactly(added.get(2), added.get(1));
        }

        @Test
        @DisplayName("an exactly full last page says there is nothing more")
        void noCursorWhenExactlyFull() {
            addFive();

            assertThat(service.list(trip, ALICE, Optional.empty(), 5).next()).isEmpty();
        }

        @Test
        @DisplayName("a limit below one is refused")
        void rejectsZeroLimit() {
            assertThatThrownBy(() -> service.list(trip, ALICE, Optional.empty(), 0))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("replacing")
    class Replacing {

        @Test
        @DisplayName("any member may edit, and the shares are worked out again")
        void anyMemberMayEdit() {
            Expense expense = service.add(trip, ALICE, dinnerSplitEqually("100.00"));
            clock.set(NOW.plusSeconds(60));

            Expense edited = service.replace(trip, expense.id(), BOB, 0, dinnerSplitEqually("300.00"));

            assertThat(edited.details().shares()).extracting(Share::amount)
                    .containsExactly(Money.ofRupees("150.00"), Money.ofRupees("150.00"));
            assertThat(edited.version()).isEqualTo(1);
            assertThat(edited.updatedAt()).isEqualTo(NOW.plusSeconds(60));
            assertThat(edited.createdBy()).isEqualTo(ALICE);
        }

        @Test
        @DisplayName("an edit made from a stale copy is refused rather than overwriting someone else's")
        void staleVersionIsRefused() {
            Expense expense = service.add(trip, ALICE, dinnerSplitEqually("100.00"));
            expenses.bumpVersion(expense.id());

            assertThatThrownBy(() -> service.replace(trip, expense.id(), BOB, 0, dinnerSplitEqually("300.00")))
                    .isInstanceOf(ExpenseVersionConflictException.class);
        }

        @Test
        @DisplayName("an edit cannot bring in someone from outside the group")
        void editChecksMembershipToo() {
            Expense expense = service.add(trip, ALICE, dinnerSplitEqually("100.00"));
            ExpenseCommand command = new ExpenseCommand(Description.of("Dinner"), Money.ofRupees("100.00"),
                    ALICE, SplitType.EQUAL, List.of(SplitInput.of(MALLORY)));

            assertThatThrownBy(() -> service.replace(trip, expense.id(), ALICE, 0, command))
                    .isInstanceOf(ParticipantNotInGroupException.class);
        }
    }

    @Nested
    @DisplayName("deleting")
    class Deleting {

        @Test
        @DisplayName("a deleted expense is kept but no longer found or listed")
        void softDeletes() {
            Expense expense = service.add(trip, ALICE, dinnerSplitEqually("100.00"));

            service.delete(trip, expense.id(), BOB);

            assertThat(expenses.isDeleted(expense.id())).isTrue();
            assertThatThrownBy(() -> service.get(trip, expense.id(), ALICE))
                    .isInstanceOf(ExpenseNotFoundException.class);
            assertThat(service.list(trip, ALICE, Optional.empty(), 10).items()).isEmpty();
        }

        @Test
        @DisplayName("deleting twice is not found the second time")
        void secondDeleteIsNotFound() {
            Expense expense = service.add(trip, ALICE, dinnerSplitEqually("100.00"));
            service.delete(trip, expense.id(), ALICE);

            assertThatThrownBy(() -> service.delete(trip, expense.id(), ALICE))
                    .isInstanceOf(ExpenseNotFoundException.class);
        }

        @Test
        @DisplayName("an unknown id is not found")
        void unknownIsNotFound() {
            assertThatThrownBy(() -> service.delete(trip, ExpenseId.of(404), ALICE))
                    .isInstanceOf(ExpenseNotFoundException.class);
        }
    }

    @Test
    @DisplayName("writes lock the group; reads do not")
    void writesLockTheGroup() {
        Expense expense = service.add(trip, ALICE, dinnerSplitEqually("100.00"));
        service.get(trip, expense.id(), ALICE);
        service.list(trip, ALICE, Optional.empty(), 10);
        service.replace(trip, expense.id(), ALICE, 0, dinnerSplitEqually("90.00"));
        service.delete(trip, expense.id(), ALICE);

        assertThat(groups.lockedGroups()).containsExactly(trip, trip, trip);
    }

    /** A clock a test can move, so ordering by creation time can be arranged. */
    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void set(Instant instant) {
            this.now = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @Nested
    @DisplayName("activity")
    class Logging {

        @Test
        @DisplayName("adding logs a snapshot of what was added")
        void addIsLogged() {
            Expense added = service.add(trip, BOB, dinnerSplitEqually("300.00"));

            assertThat(activity.all()).singleElement().satisfies(entry -> {
                assertThat(entry.group()).isEqualTo(trip);
                assertThat(entry.actor()).isEqualTo(BOB);
                assertThat(entry.at()).isEqualTo(added.createdAt());
                assertThat(entry.details()).isEqualTo(new ActivityDetails.ExpenseAdded(added.id(),
                        new ExpenseSummary(Description.of("Dinner"), Money.ofRupees("300.00"), ALICE, SplitType.EQUAL)));
            });
        }

        @Test
        @DisplayName("an edit records the values before and after")
        void editIsLoggedWithBeforeAndAfter() {
            Expense added = service.add(trip, ALICE, dinnerSplitEqually("400.00"));

            service.replace(trip, added.id(), BOB, added.version(), dinnerSplitEqually("450.00"));

            ActivityDetails.ExpenseUpdated updated = (ActivityDetails.ExpenseUpdated) activity.last().details();
            assertThat(updated.before().amount()).isEqualTo(Money.ofRupees("400.00"));
            assertThat(updated.after().amount()).isEqualTo(Money.ofRupees("450.00"));
            assertThat(updated.sharesChanged()).isTrue();
            assertThat(activity.last().actor()).isEqualTo(BOB);
        }

        @Test
        @DisplayName("a delete keeps what the expense said, so the feed can still name it")
        void deleteIsLoggedWithASnapshot() {
            Expense added = service.add(trip, ALICE, dinnerSplitEqually("300.00"));

            service.delete(trip, added.id(), BOB);

            assertThat(activity.last().details()).isEqualTo(
                    new ActivityDetails.ExpenseDeleted(added.id(), ExpenseSummary.of(added.details())));
        }

        @Test
        @DisplayName("a refused write logs nothing")
        void refusedWritesAreNotLogged() {
            Expense added = service.add(trip, ALICE, dinnerSplitEqually("300.00"));

            assertThatThrownBy(() -> service.replace(trip, added.id(), BOB, added.version() + 1,
                    dinnerSplitEqually("1.00"))).isInstanceOf(ExpenseVersionConflictException.class);
            assertThatThrownBy(() -> service.add(trip, MALLORY, dinnerSplitEqually("1.00")))
                    .isInstanceOf(GroupNotFoundException.class);

            assertThat(activity.types()).containsExactly(ActivityType.EXPENSE_ADDED);
        }
    }
}
