package com.splitter.infrastructure.persistence.expense;

import com.splitter.domain.ExpenseId;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.expense.Description;
import com.splitter.domain.expense.Expense;
import com.splitter.domain.expense.ExpenseDetails;
import com.splitter.domain.split.Share;
import com.splitter.domain.split.SplitInput;
import com.splitter.domain.split.SplitType;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** How an expense is stored. Kept apart from the domain {@link Expense} so JPA never leaks upwards. */
@Entity
@Table(name = "expenses")
class ExpenseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_id", nullable = false, updatable = false)
    private Long groupId;

    @Column(nullable = false, length = Description.MAX_LENGTH)
    private String description;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Column(name = "paid_by", nullable = false)
    private Long paidBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "split_type", nullable = false, length = 16)
    private SplitType splitType;

    @Column(name = "created_by", nullable = false, updatable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Version
    @Column(nullable = false)
    private long version;

    @OneToMany(mappedBy = "expense", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private final List<ExpenseShareEntity> shares = new ArrayList<>();

    protected ExpenseEntity() {
        // for JPA
    }

    static ExpenseEntity from(GroupId group, ExpenseDetails details, UserId createdBy, Instant at) {
        ExpenseEntity entity = new ExpenseEntity();
        entity.groupId = group.value();
        entity.createdBy = createdBy.value();
        entity.createdAt = at;
        entity.updatedAt = at;
        entity.applyScalars(details);
        return entity;
    }

    Long id() {
        return id;
    }

    long version() {
        return version;
    }

    void delete(Instant at) {
        this.deletedAt = at;
        this.updatedAt = at;
    }

    void replaceDetails(ExpenseDetails details, Instant at) {
        applyScalars(details);
        this.updatedAt = at;
        applyShares(details);
    }

    /**
     * Brings the share rows in line with the details, changing rows in place where the
     * participant is the same. Clearing the list and adding fresh rows would not work: the
     * key is (expense, user), and Hibernate inserts before it deletes, so re-adding a
     * participant would collide with their own old row.
     */
    void applyShares(ExpenseDetails details) {
        List<UserId> wanted = details.inputs().stream().map(SplitInput::participant).toList();
        shares.removeIf(share -> !wanted.contains(share.user()));

        Map<UserId, ExpenseShareEntity> existing = shares.stream()
                .collect(Collectors.toMap(ExpenseShareEntity::user, Function.identity()));
        for (int i = 0; i < details.inputs().size(); i++) {
            SplitInput input = details.inputs().get(i);
            ExpenseShareEntity row = existing.get(input.participant());
            if (row == null) {
                row = new ExpenseShareEntity(this, input.participant());
                shares.add(row);
            }
            row.assign(i, input, details.shares().get(i));
        }
    }

    private void applyScalars(ExpenseDetails details) {
        this.description = details.description().value();
        this.amountPaise = details.amount().paise();
        this.paidBy = details.paidBy().value();
        this.splitType = details.splitType();
    }

    Expense toDomain() {
        List<ExpenseShareEntity> ordered = shares.stream()
                .sorted(Comparator.comparingInt(ExpenseShareEntity::position))
                .toList();
        List<SplitInput> inputs = ordered.stream().map(ExpenseShareEntity::toInput).toList();
        List<Share> computed = ordered.stream().map(ExpenseShareEntity::toShare).toList();

        ExpenseDetails details = new ExpenseDetails(Description.of(description), Money.ofPaise(amountPaise),
                UserId.of(paidBy), splitType, inputs, computed);
        return new Expense(ExpenseId.of(id), GroupId.of(groupId), details, UserId.of(createdBy),
                createdAt, updatedAt, version);
    }
}
