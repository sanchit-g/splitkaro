package com.splitter.domain.settlement;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/**
 * Everyone's position in one group, built from the sums the database worked out.
 *
 * <p>The database adds up; this class applies the rule. Keeping the rule here means it is
 * unit-tested in plain Java rather than buried in SQL, and it checks the one thing that
 * must always hold: across a group, the balances add up to exactly zero. If they do not,
 * the queries disagree with each other, and that is reported rather than shown.
 */
public final class Ledger {

    private final Map<UserId, UserTotals> totalsByUser;

    private Ledger(Map<UserId, UserTotals> totalsByUser) {
        this.totalsByUser = Map.copyOf(totalsByUser);
    }

    /**
     * @throws IllegalArgumentException if a user appears twice
     * @throws IllegalStateException    if the balances do not add up to zero
     */
    public static Ledger of(Collection<UserTotals> totals) {
        Objects.requireNonNull(totals, "totals must not be null");
        Map<UserId, UserTotals> byUser = new HashMap<>();
        Money sum = Money.ZERO;
        for (UserTotals entry : totals) {
            Objects.requireNonNull(entry, "totals must not contain null");
            if (byUser.put(entry.user(), entry) != null) {
                throw new IllegalArgumentException(entry.user() + " appears twice in the ledger");
            }
            sum = sum.add(entry.net());
        }
        if (!sum.isZero()) {
            throw new IllegalStateException("The ledger is out of balance by " + sum);
        }
        return new Ledger(byUser);
    }

    /** Zero for someone who appears nowhere in the ledger. */
    public Money balanceOf(UserId user) {
        UserTotals totals = totalsByUser.get(user);
        return totals == null ? Money.ZERO : totals.net();
    }

    /**
     * A balance for everyone in the ledger and everyone in {@code alsoInclude}, ordered by
     * user id. People are included even at zero, so a member with no expenses still shows.
     */
    public List<Balance> balances(Collection<UserId> alsoInclude) {
        Objects.requireNonNull(alsoInclude, "alsoInclude must not be null");
        TreeSet<UserId> users = new TreeSet<>(Comparator.comparingLong(UserId::value));
        users.addAll(totalsByUser.keySet());
        users.addAll(alsoInclude);
        return users.stream().map(user -> Balance.of(user, balanceOf(user))).toList();
    }
}
