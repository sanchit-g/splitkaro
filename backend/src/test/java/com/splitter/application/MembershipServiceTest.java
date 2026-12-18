package com.splitter.application;

import com.splitter.domain.activity.ActivityDetails;
import com.splitter.domain.activity.ActivityType;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.expense.Description;
import com.splitter.domain.expense.ExpenseDetails;
import com.splitter.domain.settlement.Payment;
import com.splitter.domain.split.SplitCalculator;
import com.splitter.domain.split.SplitInput;
import com.splitter.domain.split.SplitType;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MembershipServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");
    private static final UserId ALICE = UserId.of(1);
    private static final UserId BOB = UserId.of(2);
    private static final UserId CARL = UserId.of(3);

    private InMemoryGroupRepository groups;
    private InMemoryExpenseRepository expenses;
    private InMemorySettlementRepository settlements;
    private InMemoryActivityLog activity;
    private MembershipService service;
    private Group group;

    @BeforeEach
    void setUp() {
        groups = new InMemoryGroupRepository();
        expenses = new InMemoryExpenseRepository();
        settlements = new InMemorySettlementRepository();
        activity = new InMemoryActivityLog();
        service = new MembershipService(groups, new InMemoryLedgerQueries(expenses, settlements), activity,
                Clock.fixed(NOW, ZoneOffset.UTC));
        group = groups.create(GroupName.of("Goa Trip"), ALICE, NOW);
        group = groups.save(group.withMember(BOB, NOW.plusSeconds(60)));
    }

    @Test
    @DisplayName("a member can leave")
    void memberLeaves() {
        service.leave(group.id(), BOB);

        assertThat(groups.findByIdForMember(group.id(), BOB)).isEmpty();
        assertThat(groups.findByIdForMember(group.id(), ALICE)).isPresent();
    }

    @Test
    @DisplayName("the creator cannot leave their own group")
    void creatorCannotLeave() {
        assertThatThrownBy(() -> service.leave(group.id(), ALICE))
                .isInstanceOf(CannotRemoveCreatorException.class);

        assertThat(groups.findByIdForMember(group.id(), ALICE)).isPresent();
    }

    @Test
    @DisplayName("someone outside the group is told it does not exist")
    void outsiderCannotLeave() {
        assertThatThrownBy(() -> service.leave(group.id(), CARL))
                .isInstanceOf(GroupNotFoundException.class);
    }

    @Test
    @DisplayName("the creator can remove a member")
    void creatorRemovesMember() {
        service.remove(group.id(), ALICE, BOB);

        assertThat(groups.findByIdRegardlessOfMembership(group.id()).orElseThrow().isMember(BOB))
                .isFalse();
    }

    @Test
    @DisplayName("a member cannot remove another member")
    void memberCannotRemove() {
        groups.save(groups.findByIdRegardlessOfMembership(group.id()).orElseThrow()
                .withMember(CARL, NOW));

        assertThatThrownBy(() -> service.remove(group.id(), BOB, CARL))
                .isInstanceOf(NotGroupCreatorException.class);
    }

    @Test
    @DisplayName("the creator cannot remove themselves this way either")
    void creatorCannotRemoveThemselves() {
        assertThatThrownBy(() -> service.remove(group.id(), ALICE, ALICE))
                .isInstanceOf(CannotRemoveCreatorException.class);
    }

    @Test
    @DisplayName("removing somebody who is not in the group says so")
    void removingNonMember() {
        assertThatThrownBy(() -> service.remove(group.id(), ALICE, CARL))
                .isInstanceOf(NotAMemberException.class);
    }

    @Test
    @DisplayName("an outsider removing is told the group does not exist")
    void outsiderCannotRemove() {
        assertThatThrownBy(() -> service.remove(group.id(), CARL, BOB))
                .isInstanceOf(GroupNotFoundException.class);
    }

    @Test
    @DisplayName("leaving a group that does not exist is not found")
    void leavingMissingGroup() {
        assertThatThrownBy(() -> service.leave(GroupId.of(999), ALICE))
                .isInstanceOf(GroupNotFoundException.class);
    }

    /** ₹100 paid by {@code payer}, split equally between Alice and Bob. */
    private static ExpenseDetails splitEquallyWithBob(String description, UserId payer) {
        return ExpenseDetails.split(Description.of(description), Money.ofRupees("100"), payer, SplitType.EQUAL,
                List.of(SplitInput.of(ALICE), SplitInput.of(BOB)), SplitCalculator.withDefaults());
    }

    /** Alice pays 100, split equally with Bob: Bob owes 50, Alice is owed 50. */
    private void aliceLendsBobFifty() {
        expenses.create(group.id(), splitEquallyWithBob("Dinner", ALICE), ALICE, NOW);
    }

    @Test
    @DisplayName("a member who owes money cannot leave, and is told how much")
    void owingMemberCannotLeave() {
        aliceLendsBobFifty();

        assertThatThrownBy(() -> service.leave(group.id(), BOB))
                .isInstanceOf(OutstandingBalanceException.class)
                .hasMessageContaining("still owes ₹50.00");
        assertThat(groups.findByIdForMember(group.id(), BOB)).isPresent();
    }

    @Test
    @DisplayName("a member who is owed money cannot leave either")
    void owedMemberCannotLeave() {
        expenses.create(group.id(), splitEquallyWithBob("Taxi", BOB), BOB, NOW);

        assertThatThrownBy(() -> service.leave(group.id(), BOB))
                .isInstanceOf(OutstandingBalanceException.class)
                .hasMessageContaining("is still owed ₹50.00");
    }

    @Test
    @DisplayName("once settled up, the member can leave")
    void settledMemberCanLeave() {
        aliceLendsBobFifty();
        settlements.create(group.id(), new Payment(BOB, ALICE,
                Money.ofRupees("50")), BOB, NOW);

        service.leave(group.id(), BOB);

        assertThat(groups.findByIdForMember(group.id(), BOB)).isEmpty();
    }

    @Test
    @DisplayName("the creator cannot remove someone who still owes money")
    void cannotRemoveAnOwingMember() {
        aliceLendsBobFifty();

        assertThatThrownBy(() -> service.remove(group.id(), ALICE, BOB))
                .isInstanceOf(OutstandingBalanceException.class);
    }

    @Test
    @DisplayName("leaving and removing both take the group lock before checking the balance")
    void takesTheGroupLock() {
        service.leave(group.id(), BOB);

        assertThat(groups.lockedGroups()).containsExactly(group.id());
    }

    @Test
    @DisplayName("leaving is logged, since the membership row itself is deleted")
    void leavingIsLogged() {
        service.leave(group.id(), BOB);

        assertThat(activity.all()).singleElement().satisfies(entry -> {
            assertThat(entry.actor()).isEqualTo(BOB);
            assertThat(entry.details()).isEqualTo(new ActivityDetails.MemberLeft());
            assertThat(entry.at()).isEqualTo(NOW);
        });
    }

    @Test
    @DisplayName("a removal is logged by the creator and names who was removed")
    void removalIsLogged() {
        service.remove(group.id(), ALICE, BOB);

        assertThat(activity.all()).singleElement().satisfies(entry -> {
            assertThat(entry.actor()).isEqualTo(ALICE);
            assertThat(entry.details()).isEqualTo(new ActivityDetails.MemberRemoved(BOB));
        });
    }

    @Test
    @DisplayName("a refused leave logs nothing")
    void refusedLeaveIsNotLogged() {
        aliceLendsBobFifty();

        assertThatThrownBy(() -> service.leave(group.id(), BOB)).isInstanceOf(OutstandingBalanceException.class);
        assertThat(activity.types()).isEmpty();
    }
}
