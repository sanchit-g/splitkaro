package com.splitter.domain.group;

/**
 * What a group is called. Trimmed and length-checked here so that no caller has to remember
 * to do it, and so the value always fits the column that stores it.
 */
public record GroupName(String value) {

    public static final int MAX_LENGTH = 100;

    public GroupName {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Group name must not be blank");
        }
        value = value.strip();
        if (value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException(
                    "Group name must be at most " + MAX_LENGTH + " characters, but was " + value.length());
        }
    }

    public static GroupName of(String value) {
        return new GroupName(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
