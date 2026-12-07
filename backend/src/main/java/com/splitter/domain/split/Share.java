package com.splitter.domain.split;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;

import java.util.Objects;

/** What one participant owes for an expense, once it has been split. */
public record Share(UserId participant, Money amount) {

    public Share {
        Objects.requireNonNull(participant, "participant must not be null");
        Objects.requireNonNull(amount, "amount must not be null");
    }
}
