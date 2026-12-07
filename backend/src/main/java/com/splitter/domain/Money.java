package com.splitter.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Currency;
import java.util.List;
import java.util.Objects;

/**
 * An immutable amount of money, held as a whole number of minor units
 * (paise for INR, cents for USD) so arithmetic is always exact.
 *
 * <p>Floating point is never used: {@code 0.1 + 0.2 != 0.3} has no place in a ledger.
 * Splitting is done through {@link #allocate(long...)} and {@link #allocateEvenly(int)},
 * which guarantee the parts add back up to exactly the original amount.
 *
 * <p>Operations involving two amounts require both to be in the same currency;
 * mixing currencies throws {@link IllegalArgumentException} rather than converting silently.
 */
public record Money(long minorUnits, Currency currency) implements Comparable<Money> {

    public Money {
        Objects.requireNonNull(currency, "currency must not be null");
    }

    public static Money of(long minorUnits, Currency currency) {
        return new Money(minorUnits, currency);
    }

    public static Money zero(Currency currency) {
        return new Money(0, currency);
    }

    /**
     * Builds an amount from major units, e.g. {@code ofMajor("2400.50", INR)} is 240050 paise.
     *
     * @throws IllegalArgumentException if the text is not a number, or carries more decimal
     *                                  places than the currency has (no silent rounding)
     */
    public static Money ofMajor(String majorAmount, Currency currency) {
        Objects.requireNonNull(majorAmount, "majorAmount must not be null");
        try {
            return ofMajor(new BigDecimal(majorAmount), currency);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not a valid amount: " + majorAmount, e);
        }
    }

    /** @see #ofMajor(String, Currency) */
    public static Money ofMajor(BigDecimal majorAmount, Currency currency) {
        Objects.requireNonNull(majorAmount, "majorAmount must not be null");
        Objects.requireNonNull(currency, "currency must not be null");
        try {
            long minorUnits = majorAmount
                    .setScale(currency.getDefaultFractionDigits(), RoundingMode.UNNECESSARY)
                    .movePointRight(currency.getDefaultFractionDigits())
                    .longValueExact();
            return new Money(minorUnits, currency);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    "Amount %s cannot be represented exactly in %s".formatted(majorAmount.toPlainString(), currency), e);
        }
    }

    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(Math.addExact(minorUnits, other.minorUnits), currency);
    }

    public Money subtract(Money other) {
        requireSameCurrency(other);
        return new Money(Math.subtractExact(minorUnits, other.minorUnits), currency);
    }

    public Money negate() {
        return new Money(Math.negateExact(minorUnits), currency);
    }

    public Money abs() {
        return minorUnits < 0 ? negate() : this;
    }

    public boolean isZero() {
        return minorUnits == 0;
    }

    public boolean isPositive() {
        return minorUnits > 0;
    }

    public boolean isNegative() {
        return minorUnits < 0;
    }

    /**
     * Splits this amount into {@code parts} pieces that sum back to exactly this amount.
     * Leftover minor units go to the earliest parts, so the result is deterministic.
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
     * <p>Minor units left over after proportional division are handed out one each to the
     * earliest parts with a positive weight, so a zero-weighted part always receives zero
     * and the result never depends on iteration order.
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
        // is a whole number of minor units smaller than the number of positive weights.
        long[] shares = new long[weights.length];
        long allocated = 0;
        for (int i = 0; i < weights.length; i++) {
            shares[i] = Math.floorDiv(Math.multiplyExact(minorUnits, weights[i]), totalWeight);
            allocated = Math.addExact(allocated, shares[i]);
        }

        long remainder = minorUnits - allocated;
        for (int i = 0; remainder > 0 && i < weights.length; i++) {
            if (weights[i] > 0) {
                shares[i]++;
                remainder--;
            }
        }

        List<Money> parts = new ArrayList<>(shares.length);
        for (long share : shares) {
            parts.add(new Money(share, currency));
        }
        return List.copyOf(parts);
    }

    /** This amount in major units, e.g. 240050 paise becomes {@code 2400.50}. */
    public BigDecimal toMajorAmount() {
        return BigDecimal.valueOf(minorUnits, currency.getDefaultFractionDigits());
    }

    @Override
    public int compareTo(Money other) {
        requireSameCurrency(other);
        return Long.compare(minorUnits, other.minorUnits);
    }

    @Override
    public String toString() {
        return currency.getCurrencyCode() + " " + toMajorAmount().toPlainString();
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "other must not be null");
        if (!currency.equals(other.currency)) {
            throw new IllegalArgumentException(
                    "Cannot combine %s and %s amounts".formatted(currency.getCurrencyCode(),
                            other.currency.getCurrencyCode()));
        }
    }
}
