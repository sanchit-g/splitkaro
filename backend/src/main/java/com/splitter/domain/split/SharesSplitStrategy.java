package com.splitter.domain.split;

import com.splitter.domain.Money;

import java.math.BigDecimal;
import java.util.List;

/**
 * Divides the total by weight, e.g. 2:1:1 when one person is sharing a room and two are not.
 *
 * <p>Weights are whole numbers and must be positive: someone who owes nothing does not belong
 * in the split at all, so a weight of zero is a mistake rather than a way to exclude them.
 */
public final class SharesSplitStrategy extends AbstractSplitStrategy {

    @Override
    public SplitType type() {
        return SplitType.SHARES;
    }

    @Override
    protected List<Share> doSplit(Money total, List<SplitInput> inputs) {
        long[] weights = new long[inputs.size()];

        for (int i = 0; i < inputs.size(); i++) {
            SplitInput input = inputs.get(i);
            weights[i] = toWeight(requireValue(input), input);
            if (weights[i] <= 0) {
                throw new IllegalArgumentException(
                        "Shares must be positive, but %s has %d".formatted(input.participant(), weights[i]));
            }
        }
        return toShares(inputs, total.allocate(weights));
    }

    private long toWeight(BigDecimal share, SplitInput input) {
        try {
            return share.longValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    "Shares must be whole numbers, but %s has %s"
                            .formatted(input.participant(), share.toPlainString()), e);
        }
    }
}
