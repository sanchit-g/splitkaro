package com.splitter.domain.split;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SharesSplitStrategyTest extends SplitStrategyContractTest {

    private final SharesSplitStrategy strategy = new SharesSplitStrategy();

    @Override
    protected SplitStrategy strategy() {
        return strategy;
    }

    @Override
    protected List<SplitInput> validInputs(Money total, List<UserId> participants) {
        return participants.stream().map(participant -> SplitInput.of(participant, 1)).toList();
    }

    @Test
    void dividesTheTotalByWeight() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), 2),
                SplitInput.of(UserId.of(2), 1),
                SplitInput.of(UserId.of(3), 1));

        List<Share> shares = strategy.split(Money.ofRupees("1000.00"), inputs);

        assertThat(shares).extracting(Share::amount)
                .containsExactly(Money.ofPaise(50000), Money.ofPaise(25000), Money.ofPaise(25000));
    }

    @Test
    void givesLeftoverPaiseToTheEarliestParticipants() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), 1),
                SplitInput.of(UserId.of(2), 1),
                SplitInput.of(UserId.of(3), 1));

        List<Share> shares = strategy.split(Money.ofRupees("100.00"), inputs);

        assertThat(shares).extracting(Share::amount)
                .containsExactly(Money.ofPaise(3334), Money.ofPaise(3333), Money.ofPaise(3333));
    }

    @Test
    void rejectsFractionalShares() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), "1.5"),
                SplitInput.of(UserId.of(2), "1"));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("100.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("whole numbers");
    }

    @Test
    void rejectsAShareOfZero() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), 1),
                SplitInput.of(UserId.of(2), 0));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("100.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("positive");
    }

    @Test
    void rejectsANegativeShare() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), 3),
                SplitInput.of(UserId.of(2), -1));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("100.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("positive");
    }

    @Test
    void rejectsAParticipantWithoutAShare() {
        List<SplitInput> inputs = List.of(
                SplitInput.of(UserId.of(1), 1),
                SplitInput.of(UserId.of(2)));

        assertThatThrownBy(() -> strategy.split(Money.ofRupees("100.00"), inputs))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("user#2");
    }
}
