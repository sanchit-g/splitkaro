package com.splitter.domain.expense;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.split.Share;
import com.splitter.domain.split.SplitCalculator;
import com.splitter.domain.split.SplitInput;
import com.splitter.domain.split.SplitType;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Everything about an expense that a person enters and may later change: what it was, how
 * much, who paid, and how it was divided.
 *
 * <p>Both the raw {@link SplitInput inputs} ("40%") and the computed {@link Share shares}
 * ("₹960.00") are kept. The shares are the ledger: balances are sums of them, and they are
 * worked out once, when the expense is saved, so a later change to rounding can never
 * rewrite history. The inputs are what the person meant, so an edit can show "40%" again.
 *
 * <p>Because the two are stored side by side, the constructor insists that they agree:
 * the same participants in the same order, and shares adding up to the amount exactly.
 */
public record ExpenseDetails(Description description, Money amount, UserId paidBy, SplitType splitType,
                             List<SplitInput> inputs, List<Share> shares) {

    public ExpenseDetails {
        Objects.requireNonNull(description, "description must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(paidBy, "paidBy must not be null");
        Objects.requireNonNull(splitType, "splitType must not be null");
        inputs = List.copyOf(Objects.requireNonNull(inputs, "inputs must not be null"));
        shares = List.copyOf(Objects.requireNonNull(shares, "shares must not be null"));

        if (!amount.isPositive()) {
            throw new IllegalArgumentException("An expense amount must be positive, but was " + amount);
        }
        if (inputs.isEmpty()) {
            throw new IllegalArgumentException("An expense needs at least one participant");
        }
        if (inputs.size() != shares.size()) {
            throw new IllegalArgumentException(
                    "%d inputs but %d shares".formatted(inputs.size(), shares.size()));
        }

        Money allocated = Money.ZERO;
        for (int i = 0; i < shares.size(); i++) {
            if (!shares.get(i).participant().equals(inputs.get(i).participant())) {
                throw new IllegalArgumentException(
                        "Share %d is for %s but its input is for %s"
                                .formatted(i, shares.get(i).participant(), inputs.get(i).participant()));
            }
            allocated = allocated.add(shares.get(i).amount());
        }
        if (!allocated.equals(amount)) {
            throw new IllegalArgumentException(
                    "Shares add up to %s, not the amount %s".formatted(allocated, amount));
        }
    }

    /**
     * Divides {@code amount} with the strategy for {@code splitType}. This is how details are
     * made from what a person entered; the canonical constructor is for reloading stored ones.
     *
     * @throws IllegalArgumentException if the inputs are not valid for that split type
     */
    public static ExpenseDetails split(Description description, Money amount, UserId paidBy,
                                       SplitType splitType, List<SplitInput> inputs, SplitCalculator calculator) {
        Objects.requireNonNull(calculator, "calculator must not be null");
        Objects.requireNonNull(inputs, "inputs must not be null");
        List<SplitInput> kept = splitType == SplitType.EQUAL ? withoutValues(inputs) : inputs;
        List<Share> shares = calculator.calculate(splitType, amount, kept);
        return new ExpenseDetails(description, amount, paidBy, splitType, kept, shares);
    }

    /**
     * An equal split ignores participant values, so keeping them would store numbers that
     * meant nothing — left over, say, from a percentage split the person switched away from.
     */
    private static List<SplitInput> withoutValues(List<SplitInput> inputs) {
        return inputs.stream()
                .map(input -> input == null ? null : SplitInput.of(input.participant()))
                .toList();
    }

    /** The payer and every participant: everyone this expense touches, payer first. */
    public Set<UserId> involvedUsers() {
        Set<UserId> users = new LinkedHashSet<>();
        users.add(paidBy);
        inputs.forEach(input -> users.add(input.participant()));
        return users;
    }
}
