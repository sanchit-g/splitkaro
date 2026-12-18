package com.splitter.application;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.expense.Description;
import com.splitter.domain.split.SplitInput;
import com.splitter.domain.split.SplitType;

import java.util.List;

/**
 * What a person entered for an expense, before it is split. The shares are not part of it:
 * the service works them out, so a client can never send shares that disagree with the inputs.
 */
public record ExpenseCommand(Description description, Money amount, UserId paidBy,
                             SplitType splitType, List<SplitInput> inputs) {

    public ExpenseCommand {
        inputs = List.copyOf(inputs);
    }
}
