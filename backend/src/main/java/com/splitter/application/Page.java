package com.splitter.application;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/** One page of a newest-first list, and where the next page starts if there is one. */
public record Page<T>(List<T> items, Optional<PageCursor> next) {

    public Page {
        items = List.copyOf(items);
    }

    /**
     * Builds a page from {@code limit + 1} rows: if the extra row came back, there is another
     * page, and it starts after the last row actually returned. Saves a count query.
     */
    static <T> Page<T> fromOneExtra(List<T> found, int limit, Function<T, PageCursor> cursorOf) {
        if (found.size() <= limit) {
            return new Page<>(found, Optional.empty());
        }
        List<T> page = found.subList(0, limit);
        return new Page<>(page, Optional.of(cursorOf.apply(page.getLast())));
    }

    static void requireValidLimit(int limit) {
        if (limit < 1) {
            throw new IllegalArgumentException("A page must hold at least one item, but limit was " + limit);
        }
    }
}
