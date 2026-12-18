package com.splitter.application;

import java.time.Instant;
import java.util.Objects;

/**
 * A position in a list ordered newest first by {@code (createdAt, id)}: "everything older
 * than this row". Used by every keyset-paged list.
 *
 * <p>Keyset pagination rather than page numbers. An offset makes the database read and
 * discard every skipped row, and shifts when somebody adds a row mid-scroll so that an
 * item is shown twice or never. A cursor costs the same on every page and does not move.
 * The id breaks ties between rows created in the same instant.
 */
public record PageCursor(Instant createdAt, long id) {

    public PageCursor {
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        if (id <= 0) {
            throw new IllegalArgumentException("A cursor id must be positive, but was " + id);
        }
    }
}
