package com.splitter.domain.split;

import com.splitter.domain.Money;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Takes each participant's amount in rupees as given, and insists they add up to the total.
 *
 * <p>Nothing is adjusted to make the numbers work: if the amounts come to ₹2399 for a ₹2400
 * bill, the split is rejected so the person entering it can fix it.
 */
public final class ExactSplitStrategy extends AbstractSplitStrategy {

    @Override
    public SplitType type() {
        return SplitType.EXACT;
    }

    @Override
    protected List<Share> doSplit(Money total, List<SplitInput> inputs) {
        List<Share> shares = new ArrayList<>(inputs.size());
        Money allocated = Money.ZERO;

        for (SplitInput input : inputs) {
            BigDecimal value = requireValue(input);
            Money amount = Money.ofRupees(value);
            if (amount.isNegative()) {
                throw new IllegalArgumentException(
                        "Exact amounts must not be negative, but %s has %s".formatted(input.participant(), amount));
            }
            allocated = allocated.add(amount);
            shares.add(new Share(input.participant(), amount));
        }

        if (!allocated.equals(total)) {
            throw new IllegalArgumentException(
                    "Exact amounts must add up to %s, but came to %s".formatted(total, allocated));
        }
        return shares;
    }
}
