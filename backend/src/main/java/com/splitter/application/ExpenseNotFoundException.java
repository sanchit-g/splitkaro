package com.splitter.application;

import com.splitter.domain.ExpenseId;
import com.splitter.domain.GroupId;

/** No live expense with that id in that group: it never existed, is elsewhere, or was deleted. */
public class ExpenseNotFoundException extends RuntimeException {

    public ExpenseNotFoundException(GroupId group, ExpenseId id) {
        super("No " + id + " in " + group);
    }
}
