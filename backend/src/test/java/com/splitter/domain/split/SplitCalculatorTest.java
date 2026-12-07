package com.splitter.domain.split;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SplitCalculatorTest {

    private static final Money TOTAL = Money.ofRupees("1000.00");

    private final SplitCalculator calculator = SplitCalculator.withDefaults();

    @Test
    void everySplitTypeHasAStrategy() {
        assertThat(calculator.supportedTypes()).containsExactlyInAnyOrder(SplitType.values());
    }

    @Test
    void runsTheEqualStrategy() {
        List<SplitInput> inputs = List.of(SplitInput.of(UserId.of(1)), SplitInput.of(UserId.of(2)));

        assertThat(calculator.calculate(SplitType.EQUAL, TOTAL, inputs))
                .extracting(Share::amount)
                .containsExactly(Money.ofPaise(50000), Money.ofPaise(50000));
    }

    @Test
    void runsTheExactStrategy() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), "600.00"),
                SplitInput.of(UserId.of(2), "400.00"));

        assertThat(calculator.calculate(SplitType.EXACT, TOTAL, inputs))
                .extracting(Share::amount)
                .containsExactly(Money.ofPaise(60000), Money.ofPaise(40000));
    }

    @Test
    void runsThePercentageStrategy() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), 75),
                SplitInput.of(UserId.of(2), 25));

        assertThat(calculator.calculate(SplitType.PERCENTAGE, TOTAL, inputs))
                .extracting(Share::amount)
                .containsExactly(Money.ofPaise(75000), Money.ofPaise(25000));
    }

    @Test
    void runsTheSharesStrategy() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), 3),
                SplitInput.of(UserId.of(2), 1));

        assertThat(calculator.calculate(SplitType.SHARES, TOTAL, inputs))
                .extracting(Share::amount)
                .containsExactly(Money.ofPaise(75000), Money.ofPaise(25000));
    }

    @Test
    void rejectsASplitTypeNothingHandles() {
        SplitCalculator equalOnly = new SplitCalculator(List.of(new EqualSplitStrategy()));
        List<SplitInput> inputs = List.of(SplitInput.of(UserId.of(1)));

        assertThatThrownBy(() -> equalOnly.calculate(SplitType.SHARES, TOTAL, inputs))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SHARES");
    }

    @Test
    void rejectsAMissingSplitType() {
        List<SplitInput> inputs = List.of(SplitInput.of(UserId.of(1)));

        assertThatThrownBy(() -> calculator.calculate(null, TOTAL, inputs))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rejectsTwoStrategiesForTheSameType() {
        List<SplitStrategy> clashing = List.of(new EqualSplitStrategy(), new EqualSplitStrategy());

        assertThatThrownBy(() -> new SplitCalculator(clashing))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("EQUAL");
    }

    @Test
    void rejectsNoStrategiesAtAll() {
        assertThatThrownBy(() -> new SplitCalculator(List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsANullStrategy() {
        assertThatThrownBy(() -> new SplitCalculator(Arrays.asList(new EqualSplitStrategy(), null)))
                .isInstanceOf(NullPointerException.class);
    }
}
