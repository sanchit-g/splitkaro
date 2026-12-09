package com.splitter.domain.settlement;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;

import java.util.Objects;

/**
 * One payment that would move a group closer to settled: {@code from} pays {@code to}.
 *
 * <p>The amount is always positive — "A pays B −₹100" is written as "B pays A ₹100" — so a
 * payment can never be read backwards.
 */
public record Payment(UserId from, UserId to, Money amount) {

    public Payment {
        Objects.requireNonNull(from, "from must not be null");
        Objects.requireNonNull(to, "to must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        if (from.equals(to)) {
            throw new IllegalArgumentException("%s cannot pay themselves".formatted(from));
        }
        if (!amount.isPositive()) {
            throw new IllegalArgumentException("A payment must be positive, but was " + amount);
        }
    }

    @Override
    public String toString() {
        return "%s pays %s %s".formatted(from, to, amount);
    }
}
