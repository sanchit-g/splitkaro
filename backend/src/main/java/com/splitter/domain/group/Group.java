package com.splitter.domain.group;

import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * A named set of people who share expenses.
 *
 * <p>Immutable: every change returns a new group, so a half-applied change cannot be left
 * behind if something fails midway. Membership is the app's unit of access — if you are not
 * in {@link #members()}, the group is not yours to see.
 *
 * <p>The creator is always a member and cannot be removed. A group with no creator would
 * have nobody entitled to rename it, so leaving is a thing only the other members can do.
 */
public record Group(GroupId id, GroupName name, UserId createdBy, List<Membership> members) {

    public Group {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(name, "name must not be null");
        Objects.requireNonNull(createdBy, "createdBy must not be null");
        Objects.requireNonNull(members, "members must not be null");
        members = List.copyOf(members);
        requireNoDuplicates(members);
        if (members.stream().noneMatch(member -> member.user().equals(createdBy))) {
            throw new IllegalArgumentException("The creator " + createdBy + " must be a member of the group");
        }
    }

    /** A brand new group, with its creator as the only member. */
    public static Group createdBy(GroupId id, GroupName name, UserId creator, Instant at) {
        return new Group(id, name, creator, List.of(new Membership(creator, at)));
    }

    public boolean isMember(UserId user) {
        return members.stream().anyMatch(member -> member.user().equals(user));
    }

    public int memberCount() {
        return members.size();
    }

    public Group withName(GroupName newName) {
        return new Group(id, newName, createdBy, members);
    }

    public Group withMember(UserId user, Instant at) {
        if (isMember(user)) {
            throw new IllegalArgumentException(user + " is already a member of " + id);
        }
        List<Membership> extended = new ArrayList<>(members);
        extended.add(new Membership(user, at));
        return new Group(id, name, createdBy, extended);
    }

    public Group withoutMember(UserId user) {
        if (user.equals(createdBy)) {
            throw new IllegalArgumentException("The creator cannot leave " + id);
        }
        if (!isMember(user)) {
            throw new IllegalArgumentException(user + " is not a member of " + id);
        }
        return new Group(id, name, createdBy,
                members.stream().filter(member -> !member.user().equals(user)).toList());
    }

    private static void requireNoDuplicates(List<Membership> members) {
        Set<UserId> seen = new HashSet<>();
        for (Membership member : members) {
            if (!seen.add(member.user())) {
                throw new IllegalArgumentException(member.user() + " is already a member of the group");
            }
        }
    }
}
