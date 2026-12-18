package com.splitter.infrastructure.persistence.expense;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

/** The composite primary key of {@code expense_shares}. */
@Embeddable
class ExpenseShareKey implements Serializable {

    @Column(name = "expense_id")
    private Long expenseId;

    @Column(name = "user_id")
    private Long userId;

    protected ExpenseShareKey() {
        // for JPA
    }

    ExpenseShareKey(Long expenseId, Long userId) {
        this.expenseId = expenseId;
        this.userId = userId;
    }

    Long userId() {
        return userId;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ExpenseShareKey key
                && Objects.equals(expenseId, key.expenseId)
                && Objects.equals(userId, key.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(expenseId, userId);
    }
}
