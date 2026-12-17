package com.splitter.infrastructure.persistence.group;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.util.Objects;

/** The composite primary key of {@code group_members}. */
@Embeddable
class MembershipKey implements Serializable {

    @Column(name = "group_id")
    private Long groupId;

    @Column(name = "user_id")
    private Long userId;

    protected MembershipKey() {
        // for JPA
    }

    MembershipKey(Long groupId, Long userId) {
        this.groupId = groupId;
        this.userId = userId;
    }

    Long userId() {
        return userId;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof MembershipKey key
                && Objects.equals(groupId, key.groupId)
                && Objects.equals(userId, key.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(groupId, userId);
    }
}
