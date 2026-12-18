package com.splitter.application;

import com.splitter.application.port.GroupRepository;
import com.splitter.application.port.LedgerQueries;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.Membership;
import com.splitter.domain.settlement.Balance;
import com.splitter.domain.settlement.DebtSimplifier;
import com.splitter.domain.settlement.Ledger;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Who is up, who is down, and the fewest payments that would settle everyone.
 *
 * <p>Balances are worked out on every read rather than stored. A stored balance is a second
 * copy of the truth that every write path must keep right — add, edit, delete, settle — and
 * one missed path makes it drift silently. Computing it cannot drift. It costs time linear
 * in a group's history, which is the point at which a stored balance would earn its keep.
 */
@Service
public class BalanceService {

    private final GroupRepository groups;
    private final LedgerQueries ledgers;
    private final DebtSimplifier simplifier;

    BalanceService(GroupRepository groups, LedgerQueries ledgers, DebtSimplifier simplifier) {
        this.groups = groups;
        this.ledgers = ledgers;
        this.simplifier = simplifier;
    }

    /**
     * Includes every current member, even at zero, and anyone no longer a member who still
     * appears in the ledger — without them the balances would not add up to zero.
     */
    @Transactional(readOnly = true)
    public GroupBalances balancesFor(GroupId groupId, UserId caller) {
        Group group = groups.findByIdForMember(groupId, caller)
                .orElseThrow(() -> new GroupNotFoundException(groupId));
        Ledger ledger = Ledger.of(ledgers.totalsFor(group.id()));
        List<Balance> balances = ledger.balances(group.members().stream().map(Membership::user).toList());
        return new GroupBalances(group, balances, simplifier.simplify(balances));
    }
}
