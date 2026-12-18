package com.splitter.domain.expense;

import com.splitter.domain.ExpenseId;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;

import java.time.Instant;
import java.util.Objects;

/**
 * An expense recorded in a group. Immutable: an edit produces a new instance.
 *
 * <p>{@code version} is the revision the expense was read at. Anyone in the group may edit
 * an expense, so two people can edit the same one at once; the version lets the second
 * save be refused instead of silently overwriting the first.
 */
public record Expense(ExpenseId id, GroupId group, ExpenseDetails details, UserId createdBy,
                      Instant createdAt, Instant updatedAt, long version) {

    public Expense {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(group, "group must not be null");
        Objects.requireNonNull(details, "details must not be null");
        Objects.requireNonNull(createdBy, "createdBy must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        if (version < 0) {
            throw new IllegalArgumentException("Version must not be negative, but was " + version);
        }
        if (updatedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("An expense cannot be updated before it was created");
        }
    }

    /**
     * The same expense with new details. The version is unchanged here; storage assigns the
     * next one when the change is saved.
     */
    public Expense withDetails(ExpenseDetails newDetails, Instant at) {
        return new Expense(id, group, newDetails, createdBy, createdAt, at, version);
    }

    public boolean isAtVersion(long expected) {
        return version == expected;
    }
}
