package com.splitter.application;

import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.expense.Description;
import com.splitter.domain.expense.ExpenseDetails;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.settlement.Balance;
import com.splitter.domain.settlement.DebtSimplifier;
import com.splitter.domain.settlement.Payment;
import com.splitter.domain.split.SplitCalculator;
import com.splitter.domain.split.SplitInput;
import com.splitter.domain.split.SplitType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BalanceServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");
    private static final UserId ASHA = UserId.of(1);
    private static final UserId BHARAT = UserId.of(2);
    private static final UserId CHETAN = UserId.of(3);
    private static final UserId DIVYA = UserId.of(4);
    private static final UserId MALLORY = UserId.of(9);

    private InMemoryGroupRepository groups;
    private InMemoryExpenseRepository expenses;
    private InMemorySettlementRepository settlements;
    private BalanceService service;
    private GroupId trip;

    @BeforeEach
    void setUp() {
        groups = new InMemoryGroupRepository();
        expenses = new InMemoryExpenseRepository();
        settlements = new InMemorySettlementRepository();
        service = new BalanceService(groups, new InMemoryLedgerQueries(expenses, settlements), new DebtSimplifier());

        Group group = groups.create(GroupName.of("Goa Trip"), ASHA, NOW);
        group = groups.save(group.withMember(BHARAT, NOW).withMember(CHETAN, NOW).withMember(DIVYA, NOW));
        trip = group.id();
    }

    private void spend(UserId payer, String amount, UserId... participants) {
        List<SplitInput> inputs = java.util.Arrays.stream(participants).map(SplitInput::of).toList();
        expenses.create(trip, ExpenseDetails.split(Description.of("Spend"), Money.ofRupees(amount), payer,
                SplitType.EQUAL, inputs, SplitCalculator.withDefaults()), payer, NOW);
    }

    @Test
    @DisplayName("a group with no expenses shows every member at zero and nothing to pay")
    void emptyGroup() {
        GroupBalances result = service.balancesFor(trip, ASHA);

        assertThat(result.balances()).extracting(Balance::net).containsOnly(Money.ZERO);
        assertThat(result.balances()).hasSize(4);
        assertThat(result.payments()).isEmpty();
    }

    @Test
    @DisplayName("balances net out expenses, and members with no activity still appear at zero")
    void netsExpenses() {
        spend(ASHA, "300", ASHA, BHARAT, CHETAN);

        GroupBalances result = service.balancesFor(trip, BHARAT);

        assertThat(result.balances()).containsExactly(
                Balance.of(ASHA, Money.ofRupees("200")),
                Balance.of(BHARAT, Money.ofRupees("-100")),
                Balance.of(CHETAN, Money.ofRupees("-100")),
                Balance.of(DIVYA, Money.ZERO));
    }

    @Test
    @DisplayName("the settle-up plan pays the debtors' way out, in the fewest transfers greedy finds")
    void suggestsPayments() {
        spend(ASHA, "300", ASHA, BHARAT, CHETAN);

        assertThat(service.balancesFor(trip, ASHA).payments()).containsExactly(
                new Payment(BHARAT, ASHA, Money.ofRupees("100")),
                new Payment(CHETAN, ASHA, Money.ofRupees("100")));
    }

    @Test
    @DisplayName("a chain of debts collapses: A owes B and B owes C becomes A pays C")
    void collapsesChains() {
        spend(BHARAT, "500", ASHA);   // Asha owes Bharat 500
        spend(CHETAN, "500", BHARAT); // Bharat owes Chetan 500

        assertThat(service.balancesFor(trip, ASHA).payments())
                .containsExactly(new Payment(ASHA, CHETAN, Money.ofRupees("500")));
    }

    @Test
    @DisplayName("recording the suggested payments brings everyone to zero")
    void followingThePlanSettlesEveryone() {
        spend(ASHA, "300", ASHA, BHARAT, CHETAN);
        spend(DIVYA, "90", ASHA, DIVYA, CHETAN);

        for (Payment payment : service.balancesFor(trip, ASHA).payments()) {
            settlements.create(trip, payment, payment.from(), NOW);
        }

        GroupBalances after = service.balancesFor(trip, ASHA);
        assertThat(after.balances()).extracting(Balance::net).containsOnly(Money.ZERO);
        assertThat(after.payments()).isEmpty();
    }

    @Test
    @DisplayName("overpaying flips who owes whom rather than being refused")
    void overpaymentFlips() {
        spend(ASHA, "100", ASHA, BHARAT);                                         // Bharat owes 50
        settlements.create(trip, new Payment(BHARAT, ASHA, Money.ofRupees("80")), BHARAT, NOW);

        assertThat(service.balancesFor(trip, ASHA).payments())
                .containsExactly(new Payment(ASHA, BHARAT, Money.ofRupees("30")));
    }

    @Test
    @DisplayName("deleted expenses and settlements stop counting")
    void ignoresDeleted() {
        spend(ASHA, "100", ASHA, BHARAT);
        expenses.delete(expenses.liveIn(trip).getFirst(), NOW);

        assertThat(service.balancesFor(trip, ASHA).payments()).isEmpty();
    }

    @Test
    @DisplayName("someone who left while owing still appears, so the balances still add up")
    void formerMembersStayInTheLedger() {
        spend(ASHA, "100", ASHA, BHARAT);
        groups.save(groups.findByIdForMember(trip, ASHA).orElseThrow().withoutMember(BHARAT));

        assertThat(service.balancesFor(trip, ASHA).balances())
                .contains(Balance.of(BHARAT, Money.ofRupees("-50")));
    }

    @Test
    @DisplayName("an outsider is told the group does not exist")
    void outsider() {
        assertThatThrownBy(() -> service.balancesFor(trip, MALLORY)).isInstanceOf(GroupNotFoundException.class);
    }

    @Test
    @DisplayName("reading balances takes no lock")
    void readsDoNotLock() {
        service.balancesFor(trip, ASHA);

        assertThat(groups.lockedGroups()).isEmpty();
    }
}
