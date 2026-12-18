package com.splitter.application;

import com.splitter.domain.expense.Expense;

import java.util.List;
import java.util.Optional;

/** One page of a group's expenses, newest first, and where the next page starts if there is one. */
public record ExpensePage(List<Expense> items, Optional<ExpenseCursor> next) {

    public ExpensePage {
        items = List.copyOf(items);
    }
}
