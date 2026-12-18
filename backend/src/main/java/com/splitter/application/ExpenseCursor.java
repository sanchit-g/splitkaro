package com.splitter.application;

import com.splitter.domain.ExpenseId;

import java.time.Instant;
import java.util.Objects;

/**
 * A position in a group's expense list: "everything older than this one".
 *
 * <p>Keyset pagination rather than page numbers. An offset makes the database read and
 * discard every skipped row, and shifts when somebody adds an expense mid-scroll so that
 * an item is shown twice or never. A cursor costs the same on every page and does not
 * move. The id breaks ties between expenses created in the same instant.
 */
public record ExpenseCursor(Instant createdAt, ExpenseId id) {

    public ExpenseCursor {
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(id, "id must not be null");
    }
}
