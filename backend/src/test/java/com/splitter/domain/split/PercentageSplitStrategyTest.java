package com.splitter.domain.split;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PercentageSplitStrategyTest extends SplitStrategyContractTest {

    private final PercentageSplitStrategy strategy = new PercentageSplitStrategy();

    @Override
    protected SplitStrategy strategy() {
        return strategy;
    }

    /** Percentages adding up to exactly 100, e.g. 33.33 / 33.33 / 33.34 for three people. */
    @Override
    protected List<SplitInput> validInputs(Money total, List<UserId> participants) {
        List<Money> basisPoints = Money.ofPaise(10_000).allocateEvenly(participants.size());
        List<SplitInput> inputs = new ArrayList<>(participants.size());
        for (int i = 0; i < participants.size(); i++) {
            inputs.add(new SplitInput(participants.get(i), BigDecimal.valueOf(basisPoints.get(i).paise(), 2)));
        }
        return inputs;
    }

    @Test
    void dividesTheTotalByPercentage() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), 40),
                SplitInput.of(UserId.of(2), 30),
                SplitInput.of(UserId.of(3), 30));

        List<Share> shares = strategy.split(Money.ofRupees("2400.00"), inputs);

        assertThat(shares).extracting(Share::amount)
                .containsExactly(Money.ofPaise(96000), Money.ofPaise(72000), Money.ofPaise(72000));
    }

    @Test
    void allowsTwoDecimalPlaces() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), "33.33"),
                SplitInput.of(UserId.of(2), "33.33"),
                SplitInput.of(UserId.of(3), "33.34"));

        List<Share> shares = strategy.split(Money.ofRupees("100.00"), inputs);

        assertThat(shares).extracting(Share::amount)
                .containsExactly(Money.ofPaise(3333), Money.ofPaise(3333), Money.ofPaise(3334));
    }

    @Test
    void allowsAParticipantOnZeroPercent() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), 0),
                SplitInput.of(UserId.of(2), 50),
                SplitInput.of(UserId.of(3), 50));

        List<Share> shares = strategy.split(Money.ofRupees("100.00"), inputs);

        assertThat(shares).extracting(Share::amount)
                .containsExactly(Money.ZERO, Money.ofPaise(5000), Money.ofPaise(5000));
    }

    @Test
    void rejectsPercentagesThatDoNotAddUpToOneHundred() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), 40),
                SplitInput.of(UserId.of(2), 40));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("100.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("add up to 100")
                .hasMessageContaining("80");
    }

    @Test
    void rejectsMoreThanTwoDecimalPlaces() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), "33.333"),
                SplitInput.of(UserId.of(2), "66.667"));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("100.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("two decimal places");
    }

    @Test
    void rejectsANegativePercentage() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), -10),
                SplitInput.of(UserId.of(2), 110));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("100.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("negative");
    }

    @Test
    void rejectsAParticipantWithoutAPercentage() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), 100),
                SplitInput.of(UserId.of(2)));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("100.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("user#2");
    }

    @Test
    void rejectsAPercentageOverOneHundred() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), 150),
                SplitInput.of(UserId.of(2), -50));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("100.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** Large enough to overflow a long once converted to basis points and summed. */
    @Test
    void rejectsAHugePercentageAsInvalidInputRatherThanOverflowing() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), "92233720368547758.07"),
                SplitInput.of(UserId.of(2), "92233720368547758.07"));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("100.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("more than 100");
    }
}
