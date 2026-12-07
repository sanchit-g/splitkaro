package com.splitter.domain.split;

import com.splitter.domain.UserId;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * One participant's contribution to a split.
 *
 * <p>What {@code value} means depends on the {@link SplitType}: an amount in rupees for
 * {@code EXACT}, a percentage for {@code PERCENTAGE}, a weight for {@code SHARES}. It is
 * unused for {@code EQUAL} and may be {@code null} there.
 */
public record SplitInput(UserId participant, BigDecimal value) {

    public SplitInput {
        Objects.requireNonNull(participant, "participant must not be null");
    }

    /** For splits that need no per-participant value, i.e. {@code EQUAL}. */
    public static SplitInput of(UserId participant) {
        return new SplitInput(participant, null);
    }

    public static SplitInput of(UserId participant, String value) {
        Objects.requireNonNull(value, "value must not be null");
        try {
            return new SplitInput(participant, new BigDecimal(value));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Not a valid value for %s: %s".formatted(participant, value), e);
        }
    }

    public static SplitInput of(UserId participant, long value) {
        return new SplitInput(participant, BigDecimal.valueOf(value));
    }

    public boolean hasValue() {
        return value != null;
    }
}
