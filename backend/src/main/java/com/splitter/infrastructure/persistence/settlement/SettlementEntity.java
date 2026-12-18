package com.splitter.infrastructure.persistence.settlement;

import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.SettlementId;
import com.splitter.domain.UserId;
import com.splitter.domain.settlement.Payment;
import com.splitter.domain.settlement.Settlement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** How a settlement is stored. Write-once apart from {@code deletedAt}. */
@Entity
@Table(name = "settlements")
class SettlementEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_id", nullable = false, updatable = false)
    private Long groupId;

    @Column(name = "from_user", nullable = false, updatable = false)
    private Long fromUser;

    @Column(name = "to_user", nullable = false, updatable = false)
    private Long toUser;

    @Column(name = "amount_paise", nullable = false, updatable = false)
    private long amountPaise;

    @Column(name = "created_by", nullable = false, updatable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected SettlementEntity() {
        // for JPA
    }

    static SettlementEntity from(GroupId group, Payment payment, UserId recordedBy, Instant at) {
        SettlementEntity entity = new SettlementEntity();
        entity.groupId = group.value();
        entity.fromUser = payment.from().value();
        entity.toUser = payment.to().value();
        entity.amountPaise = payment.amount().paise();
        entity.createdBy = recordedBy.value();
        entity.createdAt = at;
        return entity;
    }

    void delete(Instant at) {
        this.deletedAt = at;
    }

    Settlement toDomain() {
        return new Settlement(SettlementId.of(id), GroupId.of(groupId),
                new Payment(UserId.of(fromUser), UserId.of(toUser), Money.ofPaise(amountPaise)),
                UserId.of(createdBy), createdAt);
    }
}
