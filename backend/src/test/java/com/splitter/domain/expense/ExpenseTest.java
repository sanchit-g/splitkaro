package com.splitter.domain.expense;

import com.splitter.domain.ExpenseId;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.split.SplitCalculator;
import com.splitter.domain.split.SplitInput;
import com.splitter.domain.split.SplitType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExpenseTest {

    private static final UserId ALICE = UserId.of(1);
    private static final Instant CREATED = Instant.parse("2026-03-01T10:00:00Z");
    private static final Instant LATER = CREATED.plusSeconds(60);

    private static ExpenseDetails details(String description, String amount) {
        return ExpenseDetails.split(Description.of(description), Money.ofRupees(amount), ALICE,
                SplitType.EQUAL, List.of(SplitInput.of(ALICE)), SplitCalculator.withDefaults());
    }

    private static Expense expense() {
        return new Expense(ExpenseId.of(7), GroupId.of(3), details("Dinner", "100.00"), ALICE, CREATED, CREATED, 0);
    }

    @Test
    void withDetailsReplacesTheDetailsAndStampsTheUpdateTime() {
        Expense edited = expense().withDetails(details("Lunch", "80.00"), LATER);

        assertThat(edited.details().description().value()).isEqualTo("Lunch");
        assertThat(edited.updatedAt()).isEqualTo(LATER);
        assertThat(edited.createdAt()).isEqualTo(CREATED);
    }

    @Test
    void withDetailsLeavesTheVersionForStorageToAdvance() {
        assertThat(expense().withDetails(details("Lunch", "80.00"), LATER).version()).isZero();
    }

    @Test
    void knowsWhichVersionItIsAt() {
        assertThat(expense().isAtVersion(0)).isTrue();
        assertThat(expense().isAtVersion(1)).isFalse();
    }

    @Test
    void cannotBeUpdatedBeforeItWasCreated() {
        assertThatThrownBy(() -> new Expense(ExpenseId.of(7), GroupId.of(3), details("Dinner", "100.00"),
                ALICE, CREATED, CREATED.minusSeconds(1), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsANegativeVersion() {
        assertThatThrownBy(() -> new Expense(ExpenseId.of(7), GroupId.of(3), details("Dinner", "100.00"),
                ALICE, CREATED, CREATED, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void idRejectsNonPositive() {
        assertThatThrownBy(() -> ExpenseId.of(0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(ExpenseId.of(7)).hasToString("expense#7");
    }
}
