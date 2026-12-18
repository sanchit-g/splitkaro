package com.splitter.domain;

/** Identifies one entry in a group's activity feed. */
public record ActivityId(long value) {

    public ActivityId {
        if (value <= 0) {
            throw new IllegalArgumentException("Activity id must be positive, but was " + value);
        }
    }

    public static ActivityId of(long value) {
        return new ActivityId(value);
    }

    @Override
    public String toString() {
        return "activity#" + value;
    }
}
