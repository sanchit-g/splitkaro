package com.splitter.domain.expense;

/** What an expense was for, e.g. "Dinner at Thalassa". Trimmed and length-checked here. */
public record Description(String value) {

    public static final int MAX_LENGTH = 200;

    public Description {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Description must not be blank");
        }
        value = value.strip();
        if (value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException(
                    "Description must be at most " + MAX_LENGTH + " characters, but was " + value.length());
        }
    }

    public static Description of(String value) {
        return new Description(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
