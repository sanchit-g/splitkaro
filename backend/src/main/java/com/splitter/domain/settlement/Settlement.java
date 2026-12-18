package com.splitter.domain.settlement;

import com.splitter.domain.GroupId;
import com.splitter.domain.SettlementId;
import com.splitter.domain.UserId;

import java.time.Instant;
import java.util.Objects;

/**
 * A repayment that actually happened: {@code payment.from()} paid {@code payment.to()}.
 *
 * <p>Deliberately not an expense. An expense means money was spent on something; a
 * settlement means a debt was repaid. Mixing them would count repayments as spending.
 *
 * <p>A settlement is a fact, so it is never edited. A wrong one is deleted and recorded
 * again, which is also why it needs no version.
 */
public record Settlement(SettlementId id, GroupId group, Payment payment, UserId recordedBy, Instant recordedAt) {

    public Settlement {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(group, "group must not be null");
        Objects.requireNonNull(payment, "payment must not be null");
        Objects.requireNonNull(recordedBy, "recordedBy must not be null");
        Objects.requireNonNull(recordedAt, "recordedAt must not be null");
    }
}
