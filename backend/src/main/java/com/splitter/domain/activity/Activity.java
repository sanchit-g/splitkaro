package com.splitter.domain.activity;

import com.splitter.domain.ActivityId;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * One entry in a group's history: who did what, and when.
 *
 * <p>Immutable and never edited or deleted. A history you can change is not a history, and
 * the feed exists for accountability: any member may edit any expense or record any
 * settlement, and this is how everyone else finds out.
 */
public record Activity(ActivityId id, GroupId group, UserId actor, ActivityDetails details, Instant at) {

    public Activity {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(group, "group must not be null");
        Objects.requireNonNull(actor, "actor must not be null");
        Objects.requireNonNull(details, "details must not be null");
        Objects.requireNonNull(at, "at must not be null");
    }

    public ActivityType type() {
        return details.type();
    }

    /** The actor first, then everyone the details name. */
    public Set<UserId> mentionedUsers() {
        Set<UserId> users = new LinkedHashSet<>();
        users.add(actor);
        users.addAll(details.mentionedUsers());
        return users;
    }
}
