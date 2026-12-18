package com.splitter.application.port;

import com.splitter.domain.GroupId;
import com.splitter.domain.settlement.UserTotals;

import java.util.List;

/**
 * The sums a group's balances are built from, read straight from storage.
 *
 * <p>A read model rather than a method on either repository: it spans expenses and
 * settlements, and putting it on one would make that repository know the other's table.
 * The adding up happens in the database; the rule that turns sums into balances is in
 * {@link com.splitter.domain.settlement.Ledger}.
 */
public interface LedgerQueries {

    /**
     * One entry per person who paid, owed, sent or received anything in this group,
     * counting only live (not deleted) expenses and settlements.
     */
    List<UserTotals> totalsFor(GroupId group);
}
