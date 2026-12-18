package com.splitter.domain.expense;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.split.Share;
import com.splitter.domain.split.SplitCalculator;
import com.splitter.domain.split.SplitInput;
import com.splitter.domain.split.SplitType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExpenseDetailsTest {

    private static final UserId ALICE = UserId.of(1);
    private static final UserId BOB = UserId.of(2);
    private static final UserId CHETAN = UserId.of(3);
    private static final Description DINNER = Description.of("Dinner");
    private static final SplitCalculator CALCULATOR = SplitCalculator.withDefaults();

    @Test
    void splitWorksOutTheSharesAndKeepsTheInputs() {
        ExpenseDetails details = ExpenseDetails.split(DINNER, Money.ofRupees("2400.00"), ALICE,
                SplitType.PERCENTAGE,
                List.of(SplitInput.of(ALICE, 40), SplitInput.of(BOB, 30), SplitInput.of(CHETAN, 30)),
                CALCULATOR);

        assertThat(details.shares()).extracting(Share::amount)
                .containsExactly(Money.ofRupees("960.00"), Money.ofRupees("720.00"), Money.ofRupees("720.00"));
        assertThat(details.inputs()).extracting(SplitInput::value)
                .extracting(v -> v.intValue()).containsExactly(40, 30, 30);
    }

    @Test
    void splitPassesInvalidInputStraightThroughAsIllegalArgument() {
        assertThatThrownBy(() -> ExpenseDetails.split(DINNER, Money.ofRupees("100.00"), ALICE,
                SplitType.PERCENTAGE, List.of(SplitInput.of(ALICE, 60), SplitInput.of(BOB, 30)), CALCULATOR))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsSharesThatDoNotAddUpToTheAmount() {
        assertThatThrownBy(() -> new ExpenseDetails(DINNER, Money.ofRupees("100.00"), ALICE, SplitType.EQUAL,
                List.of(SplitInput.of(ALICE), SplitInput.of(BOB)),
                List.of(new Share(ALICE, Money.ofRupees("50.00")), new Share(BOB, Money.ofRupees("49.99")))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("add up");
    }

    @Test
    void rejectsSharesForDifferentPeopleThanTheInputs() {
        assertThatThrownBy(() -> new ExpenseDetails(DINNER, Money.ofRupees("100.00"), ALICE, SplitType.EQUAL,
                List.of(SplitInput.of(ALICE), SplitInput.of(BOB)),
                List.of(new Share(BOB, Money.ofRupees("50.00")), new Share(ALICE, Money.ofRupees("50.00")))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsAMismatchedNumberOfSharesAndInputs() {
        assertThatThrownBy(() -> new ExpenseDetails(DINNER, Money.ofRupees("100.00"), ALICE, SplitType.EQUAL,
                List.of(SplitInput.of(ALICE), SplitInput.of(BOB)),
                List.of(new Share(ALICE, Money.ofRupees("100.00")))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsANonPositiveAmount() {
        assertThatThrownBy(() -> new ExpenseDetails(DINNER, Money.ZERO, ALICE, SplitType.EQUAL,
                List.of(SplitInput.of(ALICE)), List.of(new Share(ALICE, Money.ZERO))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsNoParticipants() {
        assertThatThrownBy(() -> new ExpenseDetails(DINNER, Money.ofRupees("1.00"), ALICE, SplitType.EQUAL,
                List.of(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void cannotBeChangedThroughTheListsItWasBuiltFrom() {
        List<SplitInput> inputs = new ArrayList<>(List.of(SplitInput.of(ALICE)));
        ExpenseDetails details = ExpenseDetails.split(DINNER, Money.ofRupees("10.00"), ALICE,
                SplitType.EQUAL, inputs, CALCULATOR);

        inputs.add(SplitInput.of(BOB));

        assertThat(details.inputs()).hasSize(1);
        assertThatThrownBy(() -> details.shares().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void involvedUsersIncludesAPayerWhoIsNotAParticipant() {
        ExpenseDetails details = ExpenseDetails.split(DINNER, Money.ofRupees("100.00"), CHETAN,
                SplitType.EQUAL, List.of(SplitInput.of(ALICE), SplitInput.of(BOB)), CALCULATOR);

        assertThat(details.involvedUsers()).containsExactly(CHETAN, ALICE, BOB);
    }

    @Test
    void involvedUsersListsAPayingParticipantOnce() {
        ExpenseDetails details = ExpenseDetails.split(DINNER, Money.ofRupees("100.00"), ALICE,
                SplitType.EQUAL, List.of(SplitInput.of(ALICE), SplitInput.of(BOB)), CALCULATOR);

        assertThat(details.involvedUsers()).containsExactly(ALICE, BOB);
    }

    @Test
    void anEqualSplitDropsValuesItWouldIgnore() {
        ExpenseDetails details = ExpenseDetails.split(DINNER, Money.ofRupees("100.00"), ALICE,
                SplitType.EQUAL, List.of(SplitInput.of(ALICE, 70), SplitInput.of(BOB, 30)), CALCULATOR);

        assertThat(details.inputs()).noneMatch(SplitInput::hasValue);
        assertThat(details.shares()).extracting(Share::amount)
                .containsExactly(Money.ofRupees("50.00"), Money.ofRupees("50.00"));
    }
}
