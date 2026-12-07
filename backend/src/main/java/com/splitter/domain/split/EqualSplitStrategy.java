package com.splitter.domain.split;

import com.splitter.domain.Money;

import java.util.List;

/**
 * Divides the total equally. Participant values are ignored, so a client that leaves stale
 * values behind when switching split type still gets an even split.
 *
 * <p>Leftover paise go to the earliest participants, so ₹100 between three people is
 * ₹33.34, ₹33.33, ₹33.33.
 */
public final class EqualSplitStrategy extends AbstractSplitStrategy {

    @Override
    public SplitType type() {
        return SplitType.EQUAL;
    }

    @Override
    protected List<Share> doSplit(Money total, List<SplitInput> inputs) {
        return toShares(inputs, total.allocateEvenly(inputs.size()));
    }
}
