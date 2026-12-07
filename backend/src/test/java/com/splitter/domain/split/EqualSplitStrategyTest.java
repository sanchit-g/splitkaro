package com.splitter.domain.split;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EqualSplitStrategyTest extends SplitStrategyContractTest {

    private final EqualSplitStrategy strategy = new EqualSplitStrategy();

    @Override
    protected SplitStrategy strategy() {
        return strategy;
    }

    @Override
    protected List<SplitInput> validInputs(Money total, List<UserId> participants) {
        return participants.stream().map(SplitInput::of).toList();
    }

    @Test
    void dividesTheTotalEqually() {
        List<Share> shares = strategy.split(Money.ofPaise(90000), validInputs(Money.ofPaise(1), users(3)));

        assertThat(shares).extracting(Share::amount)
                .containsExactly(Money.ofPaise(30000), Money.ofPaise(30000), Money.ofPaise(30000));
    }

    @Test
    void givesLeftoverPaiseToTheEarliestParticipants() {
        List<Share> shares = strategy.split(Money.ofPaise(10000), validInputs(Money.ofPaise(1), users(3)));

        assertThat(shares).extracting(Share::amount)
                .containsExactly(Money.ofPaise(3334), Money.ofPaise(3333), Money.ofPaise(3333));
    }

    @Test
    void ignoresValuesLeftOverFromAnotherSplitType() {
        List<SplitInput> withStaleValues = List.of(
                SplitInput.of(UserId.of(1), 40),
                SplitInput.of(UserId.of(2), 30),
                SplitInput.of(UserId.of(3), 30));

        List<Share> shares = strategy.split(Money.ofPaise(90000), withStaleValues);

        assertThat(shares).extracting(Share::amount)
                .containsExactly(Money.ofPaise(30000), Money.ofPaise(30000), Money.ofPaise(30000));
    }

    @Test
    void givesTheWholeTotalToASingleParticipant() {
        List<Share> shares = strategy.split(Money.ofPaise(10000), validInputs(Money.ofPaise(1), users(1)));

        assertThat(shares).singleElement()
                .extracting(Share::amount).isEqualTo(Money.ofPaise(10000));
    }
}
