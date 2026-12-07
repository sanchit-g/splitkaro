package com.splitter.domain.split;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The safety net: a strategy that breaks the contract must fail where it is written, not
 * later in a balance that will not settle. These deliberately broken strategies prove the
 * post-conditions in {@link AbstractSplitStrategy} actually fire.
 */
class AbstractSplitStrategyTest {

    private static final Money TOTAL = Money.ofRupees("100.00");

    private static List<SplitInput> twoParticipants() {
        return List.of(SplitInput.of(UserId.of(1)), SplitInput.of(UserId.of(2)));
    }

    @Test
    void catchesAStrategyThatLosesAPaisa() {
        assertThatThrownBy(() -> new LosesAPaisa().split(TOTAL, twoParticipants()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("₹99.99");
    }

    @Test
    void catchesAStrategyThatReturnsSharesOutOfOrder() {
        assertThatThrownBy(() -> new ReturnsSharesOutOfOrder().split(TOTAL, twoParticipants()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("out of order");
    }

    @Test
    void catchesAStrategyThatDropsAParticipant() {
        assertThatThrownBy(() -> new DropsAParticipant().split(TOTAL, twoParticipants()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("1 shares for 2 participants");
    }

    private abstract static class BrokenStrategy extends AbstractSplitStrategy {
        @Override
        public SplitType type() {
            return SplitType.EQUAL;
        }

        List<Share> evenShares(Money total, List<SplitInput> inputs) {
            return new ArrayList<>(toShares(inputs, total.allocateEvenly(inputs.size())));
        }
    }

    private static final class LosesAPaisa extends BrokenStrategy {
        @Override
        protected List<Share> doSplit(Money total, List<SplitInput> inputs) {
            List<Share> shares = evenShares(total, inputs);
            Share first = shares.getFirst();
            shares.set(0, new Share(first.participant(), first.amount().subtract(Money.ofPaise(1))));
            return shares;
        }
    }

    private static final class ReturnsSharesOutOfOrder extends BrokenStrategy {
        @Override
        protected List<Share> doSplit(Money total, List<SplitInput> inputs) {
            List<Share> shares = evenShares(total, inputs);
            return shares.reversed();
        }
    }

    private static final class DropsAParticipant extends BrokenStrategy {
        @Override
        protected List<Share> doSplit(Money total, List<SplitInput> inputs) {
            return List.of(evenShares(total, inputs).getFirst());
        }
    }
}
