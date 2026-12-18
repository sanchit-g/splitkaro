package com.splitter.domain;

/** Identifies an expense. A wrapper so it can never be confused with a group or user id. */
public record ExpenseId(long value) {

    public ExpenseId {
        if (value <= 0) {
            throw new IllegalArgumentException("Expense id must be positive, but was " + value);
        }
    }

    public static ExpenseId of(long value) {
        return new ExpenseId(value);
    }

    @Override
    public String toString() {
        return "expense#" + value;
    }
}
