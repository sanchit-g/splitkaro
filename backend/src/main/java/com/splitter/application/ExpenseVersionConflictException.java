package com.splitter.application;

import com.splitter.domain.ExpenseId;

/**
 * Somebody else changed the expense after this caller read it. Saving anyway would silently
 * throw their change away, so the caller is told to reload and try again.
 */
public class ExpenseVersionConflictException extends RuntimeException {

    public ExpenseVersionConflictException(ExpenseId id) {
        super(id + " was changed by someone else; reload it and try again");
    }
}
