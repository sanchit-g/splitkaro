package com.splitter.domain.settlement;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;

import java.util.Objects;

/**
 * What one person is up or down overall, once their expenses and settlements are netted off.
 *
 * <p>A positive {@code net} means the group owes them; a negative one means they owe the
 * group. Across a whole group the balances always add up to zero.
 */
public record Balance(UserId user, Money net) {

    public Balance {
        Objects.requireNonNull(user, "user must not be null");
        Objects.requireNonNull(net, "net must not be null");
    }

    public static Balance of(UserId user, Money net) {
        return new Balance(user, net);
    }

    public boolean isSettled() {
        return net.isZero();
    }

    /** They are owed money. */
    public boolean isCreditor() {
        return net.isPositive();
    }

    /** They owe money. */
    public boolean isDebtor() {
        return net.isNegative();
    }
}
