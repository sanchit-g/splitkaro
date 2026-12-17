package com.splitter.infrastructure.persistence.group;

import com.splitter.domain.UserId;
import com.splitter.domain.group.Membership;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

import java.time.Instant;

/** One row of {@code group_members}. */
@Entity
@Table(name = "group_members")
class MembershipEntity {

    @EmbeddedId
    private MembershipKey key;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("groupId")
    @JoinColumn(name = "group_id")
    private GroupEntity group;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    protected MembershipEntity() {
        // for JPA
    }

    MembershipEntity(GroupEntity group, UserId user, Instant joinedAt) {
        this.group = group;
        this.key = new MembershipKey(group.id(), user.value());
        this.joinedAt = joinedAt;
    }

    UserId user() {
        return UserId.of(key.userId());
    }

    Membership toDomain() {
        return new Membership(user(), joinedAt);
    }
}
