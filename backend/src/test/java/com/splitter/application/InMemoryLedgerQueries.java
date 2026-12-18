package com.splitter.application;

import com.splitter.application.port.LedgerQueries;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.expense.Expense;
import com.splitter.domain.settlement.Settlement;
import com.splitter.domain.split.Share;
import com.splitter.domain.settlement.UserTotals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Adds up the in-memory expenses and settlements the same way the real queries add up the
 * tables, so service tests run on real arithmetic rather than numbers a test made up.
 */
class InMemoryLedgerQueries implements LedgerQueries {

    private final InMemoryExpenseRepository expenses;
    private final InMemorySettlementRepository settlements;

    InMemoryLedgerQueries(InMemoryExpenseRepository expenses, InMemorySettlementRepository settlements) {
        this.expenses = expenses;
        this.settlements = settlements;
    }

    @Override
    public List<UserTotals> totalsFor(GroupId group) {
        Map<UserId, long[]> sums = new LinkedHashMap<>(); // paid, owed, sent, received
        for (Expense expense : expenses.liveIn(group)) {
            add(sums, expense.details().paidBy(), 0, expense.details().amount());
            for (Share share : expense.details().shares()) {
                add(sums, share.participant(), 1, share.amount());
            }
        }
        for (Settlement settlement : settlements.liveIn(group)) {
            add(sums, settlement.payment().from(), 2, settlement.payment().amount());
            add(sums, settlement.payment().to(), 3, settlement.payment().amount());
        }
        return sums.entrySet().stream()
                .map(e -> new UserTotals(e.getKey(), Money.ofPaise(e.getValue()[0]), Money.ofPaise(e.getValue()[1]),
                        Money.ofPaise(e.getValue()[2]), Money.ofPaise(e.getValue()[3])))
                .toList();
    }

    private static void add(Map<UserId, long[]> sums, UserId user, int column, Money amount) {
        sums.computeIfAbsent(user, ignored -> new long[4])[column] += amount.paise();
    }
}
