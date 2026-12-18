package com.splitter.infrastructure.persistence.expense;

import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.split.Share;
import com.splitter.domain.split.SplitInput;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** One row of {@code expense_shares}: a participant's input and the share it came to. */
@Entity
@Table(name = "expense_shares")
class ExpenseShareEntity {

    @EmbeddedId
    private ExpenseShareKey key;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("expenseId")
    @JoinColumn(name = "expense_id")
    private ExpenseEntity expense;

    @Column(nullable = false)
    private short position;

    @Column(name = "input_value", precision = 19, scale = 2)
    private BigDecimal inputValue;

    @Column(name = "share_paise", nullable = false)
    private long sharePaise;

    protected ExpenseShareEntity() {
        // for JPA
    }

    ExpenseShareEntity(ExpenseEntity expense, UserId user) {
        this.expense = expense;
        this.key = new ExpenseShareKey(expense.id(), user.value());
    }

    UserId user() {
        return UserId.of(key.userId());
    }

    short position() {
        return position;
    }

    void assign(int position, SplitInput input, Share share) {
        this.position = (short) position;
        this.inputValue = input.value();
        this.sharePaise = share.amount().paise();
    }

    SplitInput toInput() {
        return new SplitInput(user(), inputValue);
    }

    Share toShare() {
        return new Share(user(), Money.ofPaise(sharePaise));
    }
}
