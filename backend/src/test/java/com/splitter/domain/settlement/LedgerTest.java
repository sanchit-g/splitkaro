package com.splitter.domain.settlement;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LedgerTest {

    private static final UserId ASHA = UserId.of(1);
    private static final UserId BHARAT = UserId.of(2);
    private static final UserId CHETAN = UserId.of(3);
    private static final UserId DIVYA = UserId.of(4);

    private static Money rupees(String amount) {
        return Money.ofRupees(amount);
    }

    private static UserTotals totals(UserId user, String paid, String owed, String sent, String received) {
        return new UserTotals(user, rupees(paid), rupees(owed), rupees(sent), rupees(received));
    }

    @Test
    void netIsPaidLessOwedPlusSentLessReceived() {
        assertThat(totals(ASHA, "300", "100", "20", "100").net()).isEqualTo(rupees("120"));
    }

    @Test
    void anEqualDinnerLeavesThePayerUpAndTheOthersDown() {
        // Asha pays 300 for dinner, split equally between three.
        Ledger ledger = Ledger.of(List.of(
                totals(ASHA, "300", "100", "0", "0"),
                totals(BHARAT, "0", "100", "0", "0"),
                totals(CHETAN, "0", "100", "0", "0")));

        assertThat(ledger.balanceOf(ASHA)).isEqualTo(rupees("200"));
        assertThat(ledger.balanceOf(BHARAT)).isEqualTo(rupees("-100"));
        assertThat(ledger.balanceOf(CHETAN)).isEqualTo(rupees("-100"));
    }

    @Test
    void aSettlementMovesBothPeopleTowardsZero() {
        // As above, then Bharat pays Asha 100.
        Ledger ledger = Ledger.of(List.of(
                totals(ASHA, "300", "100", "0", "100"),
                totals(BHARAT, "0", "100", "100", "0"),
                totals(CHETAN, "0", "100", "0", "0")));

        assertThat(ledger.balanceOf(ASHA)).isEqualTo(rupees("100"));
        assertThat(ledger.balanceOf(BHARAT)).isEqualTo(Money.ZERO);
    }

    @Test
    void someoneAbsentFromTheLedgerIsAtZero() {
        assertThat(Ledger.of(List.of()).balanceOf(DIVYA)).isEqualTo(Money.ZERO);
    }

    @Test
    void balancesIncludeExtraPeopleAtZeroAndAreOrderedById() {
        Ledger ledger = Ledger.of(List.of(
                totals(CHETAN, "50", "0", "0", "0"),
                totals(ASHA, "0", "50", "0", "0")));

        assertThat(ledger.balances(Set.of(DIVYA, ASHA)))
                .containsExactly(Balance.of(ASHA, rupees("-50")), Balance.of(CHETAN, rupees("50")),
                        Balance.of(DIVYA, Money.ZERO));
    }

    @Test
    void refusesALedgerThatDoesNotSumToZero() {
        assertThatThrownBy(() -> Ledger.of(List.of(
                totals(ASHA, "300", "100", "0", "0"),
                totals(BHARAT, "0", "100", "0", "0"))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("₹100.00");
    }

    @Test
    void refusesTheSamePersonTwice() {
        assertThatThrownBy(() -> Ledger.of(List.of(UserTotals.none(ASHA), UserTotals.none(ASHA))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void totalsCannotBeNegative() {
        assertThatThrownBy(() -> totals(ASHA, "-1", "0", "0", "0")).isInstanceOf(IllegalArgumentException.class);
    }
}
