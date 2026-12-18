package com.splitter.domain.activity;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.expense.Description;
import com.splitter.domain.expense.ExpenseDetails;
import com.splitter.domain.split.SplitType;

import java.util.Objects;

/**
 * What a feed shows about an expense, frozen at the moment of the event.
 *
 * <p>A snapshot, not a reference: "Asha added Dinner (₹300)" must still say ₹300 after
 * someone edits it to ₹350, or the history would rewrite itself. The individual shares are
 * left out on purpose; they would bloat every entry, and nobody reads a feed for them.
 */
public record ExpenseSummary(Description description, Money amount, UserId paidBy, SplitType splitType) {

    public ExpenseSummary {
        Objects.requireNonNull(description, "description must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
        Objects.requireNonNull(paidBy, "paidBy must not be null");
        Objects.requireNonNull(splitType, "splitType must not be null");
    }

    public static ExpenseSummary of(ExpenseDetails details) {
        return new ExpenseSummary(details.description(), details.amount(), details.paidBy(), details.splitType());
    }
}
