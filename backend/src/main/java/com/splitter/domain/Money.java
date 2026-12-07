package com.splitter.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * An immutable rupee amount, held as a whole number of paise so arithmetic is always exact.
 *
 * <p>Floating point is never used: {@code 0.1 + 0.2 != 0.3} has no place in a ledger.
 * Rupees appear only at the edges — {@link #ofRupees(String)} on the way in and
 * {@link #toRupees()} on the way out. Everything in between is paise.
 *
 * <p>Splitting is done through {@link #allocate(long...)} and {@link #allocateEvenly(int)},
 * which guarantee the parts add back up to exactly the original amount.
 *
 * <p>The MVP handles INR only. Supporting other currencies means adding a currency to this
 * record and rejecting operations that mix two of them.
 */
public record Money(long paise) implements Comparable<Money> {

    public static final Money ZERO = new Money(0);

    /** Decimal places in a rupee amount; 1 rupee = 100 paise. */
    private static final int DECIMAL_PLACES = 2;

    public static Money ofPaise(long paise) {
        return new Money(paise);
    }

    /**
     * Builds an amount from rupees, e.g. {@code ofRupees("2400.50")} is 240050 paise.
     *
     * @throws IllegalArgumentException if the text is not a number, or has more than two
     *                                  decimal places (no silent rounding)
     */
    public static Money ofRupees(String rupees) {
        Objects.requireNonNull(rupees, "rupees must not be null");
        try {
            return ofRupees(new BigDecimal(rupees));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not a valid amount: " + rupees, e);
        }
    }

    /** @see #ofRupees(String) */
    public static Money ofRupees(BigDecimal rupees) {
        Objects.requireNonNull(rupees, "rupees must not be null");
        try {
            return new Money(rupees
                    .setScale(DECIMAL_PLACES, RoundingMode.UNNECESSARY)
                    .movePointRight(DECIMAL_PLACES)
                    .longValueExact());
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    "Amount %s cannot be represented exactly in paise".formatted(rupees.toPlainString()), e);
        }
    }

    public Money add(Money other) {
        return new Money(Math.addExact(paise, other.paise));
    }

    public Money subtract(Money other) {
        return new Money(Math.subtractExact(paise, other.paise));
    }

    public Money negate() {
        return new Money(Math.negateExact(paise));
    }

    public Money abs() {
        return paise < 0 ? negate() : this;
    }

    public boolean isZero() {
        return paise == 0;
    }

    public boolean isPositive() {
        return paise > 0;
    }

    public boolean isNegative() {
        return paise < 0;
    }

    /**
     * Splits this amount into {@code parts} pieces that sum back to exactly this amount.
     * Leftover paise go to the earliest parts, so the result is deterministic.
     *
     * @throws IllegalArgumentException if {@code parts} is not positive
     */
    public List<Money> allocateEvenly(int parts) {
        if (parts <= 0) {
            throw new IllegalArgumentException("Number of parts must be positive, but was " + parts);
        }
        long[] weights = new long[parts];
        Arrays.fill(weights, 1L);
        return allocate(weights);
    }

    /**
     * Splits this amount in proportion to {@code weights} — shares (2:1:1), percentages
     * (40, 30, 30) or basis points — so that the parts sum back to exactly this amount.
     *
     * <p>Paise left over after proportional division are handed out one each to the earliest
     * parts with a positive weight, so a zero-weighted part always receives zero and the
     * result never depends on iteration order.
     *
     * @throws IllegalArgumentException if no weights are given, any weight is negative,
     *                                  or every weight is zero
     */
    public List<Money> allocate(long... weights) {
        Objects.requireNonNull(weights, "weights must not be null");
        if (weights.length == 0) {
            throw new IllegalArgumentException("At least one weight is required");
        }

        long totalWeight = 0;
        for (long weight : weights) {
            if (weight < 0) {
                throw new IllegalArgumentException("Weights must not be negative, but was " + weight);
            }
            totalWeight = Math.addExact(totalWeight, weight);
        }
        if (totalWeight == 0) {
            throw new IllegalArgumentException("At least one weight must be positive");
        }

        // Floor division first: every part is at most its exact share, so the shortfall
        // is a whole number of paise smaller than the number of positive weights.
        long[] shares = new long[weights.length];
        long allocated = 0;
        for (int i = 0; i < weights.length; i++) {
            shares[i] = Math.floorDiv(Math.multiplyExact(paise, weights[i]), totalWeight);
            allocated = Math.addExact(allocated, shares[i]);
        }

        long remainder = paise - allocated;
        for (int i = 0; remainder > 0 && i < weights.length; i++) {
            if (weights[i] > 0) {
                shares[i]++;
                remainder--;
            }
        }

        List<Money> parts = new ArrayList<>(shares.length);
        for (long share : shares) {
            parts.add(new Money(share));
        }
        return List.copyOf(parts);
    }

    /** This amount in rupees, e.g. 240050 paise becomes {@code 2400.50}. */
    public BigDecimal toRupees() {
        return BigDecimal.valueOf(paise, DECIMAL_PLACES);
    }

    @Override
    public int compareTo(Money other) {
        return Long.compare(paise, other.paise);
    }

    @Override
    public String toString() {
        return "₹" + toRupees().toPlainString();
    }
}
