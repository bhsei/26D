package com.newera.pos.application.interfaces;

import java.util.List;

/**
 * Page: one page of a list of the store database for the store manager (limit and offset, system_interfaces.md §3.6).
 * The lists are read from the store database (AD-05), so a page can also say that it could not be read.
 *
 * @param status  OK, or NOT_AVAILABLE when the store database cannot be reached (the handler answers 409)
 * @param items   the rows of the page, at most {@code limit}; empty when NOT_AVAILABLE
 * @param hasMore true when there are more rows after this page
 */
public record Page<T>(Status status, List<T> items, boolean hasMore) {

    public enum Status { OK, NOT_AVAILABLE }

    public Page {
        items = List.copyOf(items);
    }

    public static <T> Page<T> of(List<T> items, boolean hasMore) {
        return new Page<>(Status.OK, items, hasMore);
    }

    public static <T> Page<T> notAvailable() {
        return new Page<>(Status.NOT_AVAILABLE, List.of(), false);
    }
}
