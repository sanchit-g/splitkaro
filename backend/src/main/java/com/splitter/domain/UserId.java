package com.splitter.domain;

/**
 * Identifies a user. A wrapper rather than a bare {@code long} so that a group id or an
 * expense id can never be passed where a user is expected.
 */
public record UserId(long value) {

    public UserId {
        if (value <= 0) {
            throw new IllegalArgumentException("User id must be positive, but was " + value);
        }
    }

    public static UserId of(long value) {
        return new UserId(value);
    }

    @Override
    public String toString() {
        return "user#" + value;
    }
}
