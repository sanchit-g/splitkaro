package com.splitter.domain.split;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Enforces the {@link SplitStrategy} contract so each strategy only has to work out the
 * amounts. Arguments are validated before {@link #doSplit}, and the result is checked
 * after it — a strategy that loses or invents a paisa fails here rather than in the ledger.
 */
public abstract class AbstractSplitStrategy implements SplitStrategy {

    @Override
    public final List<Share> split(Money total, List<SplitInput> inputs) {
        requireValidArguments(total, inputs);

        List<Share> shares = doSplit(total, inputs);

        requireValidResult(total, inputs, shares);
        return List.copyOf(shares);
    }

    /** Works out each participant's amount. Arguments are already validated. */
    protected abstract List<Share> doSplit(Money total, List<SplitInput> inputs);

    /** The participant's value, or a clear failure if this split type needs one and it is missing. */
    protected BigDecimal requireValue(SplitInput input) {
        if (!input.hasValue()) {
            throw new IllegalArgumentException(
                    "A %s split needs a value for %s".formatted(type(), input.participant()));
        }
        return input.value();
    }

    /** Pairs each participant with the amount allocated to them, keeping the input order. */
    protected List<Share> toShares(List<SplitInput> inputs, List<Money> amounts) {
        List<Share> shares = new ArrayList<>(inputs.size());
        for (int i = 0; i < inputs.size(); i++) {
            shares.add(new Share(inputs.get(i).participant(), amounts.get(i)));
        }
        return shares;
    }

    private void requireValidArguments(Money total, List<SplitInput> inputs) {
        Objects.requireNonNull(total, "total must not be null");
        Objects.requireNonNull(inputs, "inputs must not be null");
        if (!total.isPositive()) {
            throw new IllegalArgumentException("An expense total must be positive, but was " + total);
        }
        if (inputs.isEmpty()) {
            throw new IllegalArgumentException("A split needs at least one participant");
        }

        Set<UserId> seen = new HashSet<>();
        for (SplitInput input : inputs) {
            if (input == null) {
                throw new IllegalArgumentException("Participants must not be null");
            }
            if (!seen.add(input.participant())) {
                throw new IllegalArgumentException("Participant %s appears twice".formatted(input.participant()));
            }
        }
    }

    private void requireValidResult(Money total, List<SplitInput> inputs, List<Share> shares) {
        if (shares == null || shares.size() != inputs.size()) {
            throw new IllegalStateException(
                    "%s returned %s shares for %d participants"
                            .formatted(getClass().getSimpleName(),
                                    shares == null ? "null" : shares.size(), inputs.size()));
        }

        Money allocated = Money.ZERO;
        for (int i = 0; i < shares.size(); i++) {
            Share share = shares.get(i);
            if (!share.participant().equals(inputs.get(i).participant())) {
                throw new IllegalStateException(
                        "%s returned shares out of order: expected %s at position %d but got %s"
                                .formatted(getClass().getSimpleName(), inputs.get(i).participant(), i,
                                        share.participant()));
            }
            allocated = allocated.add(share.amount());
        }

        if (!allocated.equals(total)) {
            throw new IllegalStateException(
                    "%s split %s into shares totalling %s"
                            .formatted(getClass().getSimpleName(), total, allocated));
        }
    }
}
