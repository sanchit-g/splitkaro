package com.splitter.application;

import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.UserId;

/**
 * Someone cannot leave a group, or be removed from it, while they are not square with it.
 * Their debt, or what they are owed, would otherwise stay on everyone else's books with
 * nobody able to settle it.
 */
public class OutstandingBalanceException extends RuntimeException {

    public OutstandingBalanceException(GroupId group, UserId user, Money balance) {
        super("%s %s in %s; settle up first".formatted(user,
                balance.isNegative() ? "still owes " + balance.abs() : "is still owed " + balance, group));
    }
}
