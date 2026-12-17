package com.splitter.infrastructure.persistence.invite;

import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.invite.Invite;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** How a group's invitation is stored. Holds the token's hash; the token is never persisted. */
@Entity
@Table(name = "group_invites")
class InviteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_id", nullable = false, updatable = false)
    private Long groupId;

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    protected InviteEntity() {
        // for JPA
    }

    static InviteEntity from(Invite invite) {
        InviteEntity entity = new InviteEntity();
        entity.groupId = invite.group().value();
        entity.apply(invite);
        return entity;
    }

    void apply(Invite invite) {
        this.tokenHash = invite.tokenHash();
        this.createdBy = invite.createdBy().value();
        this.createdAt = invite.createdAt();
        this.expiresAt = invite.expiresAt();
    }

    Invite toDomain() {
        return new Invite(GroupId.of(groupId), tokenHash, UserId.of(createdBy), createdAt, expiresAt);
    }
}
