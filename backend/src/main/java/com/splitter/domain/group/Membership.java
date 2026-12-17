package com.splitter.domain.group;

import com.splitter.domain.UserId;

import java.time.Instant;
import java.util.Objects;

/** One person's place in a group, and when they took it. */
public record Membership(UserId user, Instant joinedAt) {

    public Membership {
        Objects.requireNonNull(user, "user must not be null");
        Objects.requireNonNull(joinedAt, "joinedAt must not be null");
    }
}
