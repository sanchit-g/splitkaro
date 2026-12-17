package com.splitter.domain.invite;

import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/**
 * A standing invitation to one group: whoever holds the link may join.
 *
 * <p>Holds the token's hash, never the token. Checking an invitation therefore means hashing
 * what the visitor presented and looking that up, not decrypting anything.
 *
 * <p>{@code expiresAt} is optional. An invitation without one lasts until it is rotated,
 * which is what a group link in a chat thread needs to do.
 */
public record Invite(GroupId group, String tokenHash, UserId createdBy, Instant createdAt, Instant expiresAt) {

    public Invite {
        Objects.requireNonNull(group, "group must not be null");
        Objects.requireNonNull(createdBy, "createdBy must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        if (tokenHash == null || tokenHash.isBlank()) {
            throw new IllegalArgumentException("Token hash must not be blank");
        }
        if (expiresAt != null && !expiresAt.isAfter(createdAt)) {
            throw new IllegalArgumentException("An invite cannot expire before it was created");
        }
    }

    /** An invitation that lasts until somebody rotates it. */
    public static Invite neverExpiring(GroupId group, InviteToken token, UserId createdBy, Instant at) {
        return new Invite(group, token.hash(), createdBy, at, null);
    }

    public Optional<Instant> expiry() {
        return Optional.ofNullable(expiresAt);
    }

    public boolean isExpired(Instant now) {
        return expiresAt != null && !now.isBefore(expiresAt);
    }

    /** Whether the token someone presented is the one behind this invitation. */
    public boolean accepts(InviteToken presented) {
        return presented.matches(tokenHash);
    }
}
