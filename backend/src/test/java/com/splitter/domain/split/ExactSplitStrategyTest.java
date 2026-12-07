package com.splitter.domain.split;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExactSplitStrategyTest extends SplitStrategyContractTest {

    private final ExactSplitStrategy strategy = new ExactSplitStrategy();

    @Override
    protected SplitStrategy strategy() {
        return strategy;
    }

    @Override
    protected List<SplitInput> validInputs(Money total, List<UserId> participants) {
        List<Money> amounts = total.allocateEvenly(participants.size());
        List<SplitInput> inputs = new ArrayList<>(participants.size());
        for (int i = 0; i < participants.size(); i++) {
            inputs.add(new SplitInput(participants.get(i), amounts.get(i).toRupees()));
        }
        return inputs;
    }

    @Test
    void usesTheAmountsAsGiven() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), "1200.00"),
                SplitInput.of(UserId.of(2), "800.50"),
                SplitInput.of(UserId.of(3), "399.50"));

        List<Share> shares = strategy.split(Money.ofRupees("2400.00"), inputs);

        assertThat(shares).extracting(Share::amount)
                .containsExactly(Money.ofPaise(120000), Money.ofPaise(80050), Money.ofPaise(39950));
    }

    @Test
    void rejectsAmountsThatDoNotAddUpToTheTotal() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), "1200.00"),
                SplitInput.of(UserId.of(2), "1199.00"));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("2400.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("₹2400.00")
                .hasMessageContaining("₹2399.00");
    }

    @Test
    void allowsAParticipantToOweNothing() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), "2400.00"),
                SplitInput.of(UserId.of(2), "0.00"));

        List<Share> shares = strategy.split(Money.ofRupees("2400.00"), inputs);

        assertThat(shares).extracting(Share::amount).containsExactly(Money.ofPaise(240000), Money.ZERO);
    }

    @Test
    void rejectsANegativeAmount() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), "2500.00"),
                SplitInput.of(UserId.of(2), "-100.00"));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("2400.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("negative");
    }

    @Test
    void rejectsFractionsOfAPaisa() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), "10.005"),
                SplitInput.of(UserId.of(2), "9.995"));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("20.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsAParticipantWithoutAnAmount() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), "2400.00"),
                SplitInput.of(UserId.of(2)));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("2400.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("user#2");
    }
}
