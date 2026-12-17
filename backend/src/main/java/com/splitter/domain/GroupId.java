package com.splitter.domain;

/**
 * Identifies a group. A wrapper rather than a bare {@code long} so that a user id can never
 * be passed where a group is expected.
 */
public record GroupId(long value) {

    public GroupId {
        if (value <= 0) {
            throw new IllegalArgumentException("Group id must be positive, but was " + value);
        }
    }

    public static GroupId of(long value) {
        return new GroupId(value);
    }

    @Override
    public String toString() {
        return "group#" + value;
    }
}
