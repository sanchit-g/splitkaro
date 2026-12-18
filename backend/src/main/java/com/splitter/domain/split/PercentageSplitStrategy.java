package com.splitter.domain.split;

import com.splitter.domain.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Divides the total by percentage. The percentages must add up to exactly 100.
 *
 * <p>Percentages are converted to basis points (hundredths of a percent) so that
 * 33.33 / 33.33 / 33.34 is expressible, then handed to {@link Money#allocate(long...)},
 * which guarantees the shares still add up to the total.
 */
public final class PercentageSplitStrategy extends AbstractSplitStrategy {

    private static final int BASIS_POINT_SCALE = 2;
    private static final long BASIS_POINTS_IN_FULL = 10_000L;
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    @Override
    public SplitType type() {
        return SplitType.PERCENTAGE;
    }

    @Override
    protected List<Share> doSplit(Money total, List<SplitInput> inputs) {
        long[] basisPoints = new long[inputs.size()];
        long allocated = 0;

        for (int i = 0; i < inputs.size(); i++) {
            SplitInput input = inputs.get(i);
            BigDecimal percentage = requireValue(input);
            if (percentage.signum() < 0) {
                throw new IllegalArgumentException(
                        "Percentages must not be negative, but %s has %s".formatted(input.participant(), percentage));
            }
            // Checked before the arithmetic so that an absurd value is reported as bad input,
            // not as an overflow out of Math.addExact.
            if (percentage.compareTo(ONE_HUNDRED) > 0) {
                throw new IllegalArgumentException(
                        "A percentage cannot be more than 100, but %s has %s"
                                .formatted(input.participant(), percentage.toPlainString()));
            }
            basisPoints[i] = toBasisPoints(percentage, input);
            allocated = Math.addExact(allocated, basisPoints[i]);
        }

        if (allocated != BASIS_POINTS_IN_FULL) {
            throw new IllegalArgumentException(
                    "Percentages must add up to 100, but came to %s"
                            .formatted(BigDecimal.valueOf(allocated, BASIS_POINT_SCALE).stripTrailingZeros()
                                    .toPlainString()));
        }
        return toShares(inputs, total.allocate(basisPoints));
    }

    private long toBasisPoints(BigDecimal percentage, SplitInput input) {
        try {
            return percentage
                    .setScale(BASIS_POINT_SCALE, RoundingMode.UNNECESSARY)
                    .movePointRight(BASIS_POINT_SCALE)
                    .longValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    "Percentages take at most two decimal places, but %s has %s"
                            .formatted(input.participant(), percentage.toPlainString()), e);
        }
    }
}
