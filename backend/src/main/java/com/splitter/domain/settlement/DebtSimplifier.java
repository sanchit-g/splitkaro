package com.splitter.domain.settlement;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Turns a group's net balances into a short list of payments that settles everyone up.
 *
 * <p>Who owes whom stops mattering once you only care about getting square: if Asha owes
 * Bharat ₹500 and Bharat owes Chetan ₹500, Asha can pay Chetan directly and all three are
 * done in one transfer instead of two.
 *
 * <p>The method is greedy: repeatedly make the largest debtor pay the largest creditor as
 * much as it can. Each payment settles at least one of the two people completely, so
 * <strong>n people never need more than n−1 payments</strong>, and in practice far fewer.
 *
 * <p>This is a heuristic, not a proven minimum. Finding the fewest possible payments means
 * finding groups whose balances cancel exactly, which is NP-hard, so no practical algorithm
 * always wins. The n−1 bound is guaranteed, which is what matters for a group of friends.
 *
 * <p>Ties are broken by user id, so the same balances always produce the same payments
 * whatever order they arrive in — a suggestion that reshuffles on every refresh is useless.
 */
public final class DebtSimplifier {

    /** Largest amount first; same amounts settle in user id order so results are stable. */
    private static final Comparator<Owing> LARGEST_FIRST =
            Comparator.comparing(Owing::amount).reversed()
                    .thenComparingLong(owing -> owing.user().value());

    /**
     * @param balances each person's net position; people already settled may be included
     *                 and are ignored
     * @return the payments to make, in the order they were worked out
     * @throws IllegalArgumentException if a user appears twice, or the balances do not add
     *                                  up to zero (money cannot appear or vanish)
     */
    public List<Payment> simplify(Collection<Balance> balances) {
        Objects.requireNonNull(balances, "balances must not be null");

        PriorityQueue<Owing> creditors = new PriorityQueue<>(LARGEST_FIRST);
        PriorityQueue<Owing> debtors = new PriorityQueue<>(LARGEST_FIRST);
        requireBalanced(balances, creditors, debtors);

        List<Payment> payments = new ArrayList<>();
        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            Owing creditor = creditors.poll();
            Owing debtor = debtors.poll();

            Money amount = min(creditor.amount(), debtor.amount());
            payments.add(new Payment(debtor.user(), creditor.user(), amount));

            // At least one of the two is now settled; whoever is left goes back in the queue.
            Money creditorLeft = creditor.amount().subtract(amount);
            if (creditorLeft.isPositive()) {
                creditors.add(new Owing(creditor.user(), creditorLeft));
            }
            Money debtorLeft = debtor.amount().subtract(amount);
            if (debtorLeft.isPositive()) {
                debtors.add(new Owing(debtor.user(), debtorLeft));
            }
        }
        return List.copyOf(payments);
    }

    private void requireBalanced(Collection<Balance> balances,
                                 PriorityQueue<Owing> creditors,
                                 PriorityQueue<Owing> debtors) {
        Set<UserId> seen = new HashSet<>();
        Money total = Money.ZERO;

        for (Balance balance : balances) {
            Objects.requireNonNull(balance, "balances must not contain null");
            if (!seen.add(balance.user())) {
                throw new IllegalArgumentException("%s appears twice".formatted(balance.user()));
            }
            total = total.add(balance.net());

            if (balance.isCreditor()) {
                creditors.add(new Owing(balance.user(), balance.net()));
            } else if (balance.isDebtor()) {
                debtors.add(new Owing(balance.user(), balance.net().negate()));
            }
        }

        if (!total.isZero()) {
            throw new IllegalArgumentException(
                    "Balances must add up to zero, but came to " + total);
        }
    }

    private static Money min(Money first, Money second) {
        return first.compareTo(second) <= 0 ? first : second;
    }

    /** How much one person still owes or is still owed, always as a positive amount. */
    private record Owing(UserId user, Money amount) {
    }
}
