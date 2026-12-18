package com.splitter.domain.settlement;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;

import java.util.Objects;

/**
 * The four sums that make up one person's position in a group.
 *
 * <p>{@code paid}: expenses they paid for. {@code owed}: their shares of expenses.
 * {@code sent}: settlements they paid. {@code received}: settlements paid to them.
 */
public record UserTotals(UserId user, Money paid, Money owed, Money sent, Money received) {

    public UserTotals {
        Objects.requireNonNull(user, "user must not be null");
        Objects.requireNonNull(paid, "paid must not be null");
        Objects.requireNonNull(owed, "owed must not be null");
        Objects.requireNonNull(sent, "sent must not be null");
        Objects.requireNonNull(received, "received must not be null");
        if (paid.isNegative() || owed.isNegative() || sent.isNegative() || received.isNegative()) {
            throw new IllegalArgumentException("Totals cannot be negative: " + this);
        }
    }

    public static UserTotals none(UserId user) {
        return new UserTotals(user, Money.ZERO, Money.ZERO, Money.ZERO, Money.ZERO);
    }

    /**
     * Positive when the group owes them. Paying for an expense or sending a settlement
     * moves it up; a share of an expense or receiving a settlement moves it down.
     */
    public Money net() {
        return paid.subtract(owed).add(sent).subtract(received);
    }
}
