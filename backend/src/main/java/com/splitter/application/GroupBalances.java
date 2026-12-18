package com.splitter.application;

import com.splitter.domain.group.Group;
import com.splitter.domain.settlement.Balance;
import com.splitter.domain.settlement.Payment;

import java.util.List;

/**
 * Everyone's balance in a group and the payments that would settle it, worked out from one
 * read so the two always agree. Two separate requests could straddle a change and show a
 * plan that does not match the balances beside it.
 */
public record GroupBalances(Group group, List<Balance> balances, List<Payment> payments) {

    public GroupBalances {
        balances = List.copyOf(balances);
        payments = List.copyOf(payments);
    }
}
