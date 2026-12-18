package com.splitter.application;

import com.splitter.application.port.ActivityQueries;
import com.splitter.application.port.GroupRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.activity.Activity;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Reading what happened: one group's history, or everything across the caller's groups.
 *
 * <p>Writing is not here. Each service appends its own entry through {@code ActivityLog}
 * in the same transaction as the change, which is the only way the two stay in step.
 */
@Service
public class ActivityService {

    private final GroupRepository groups;
    private final ActivityQueries activity;

    ActivityService(GroupRepository groups, ActivityQueries activity) {
        this.groups = groups;
        this.activity = activity;
    }

    /**
     * One group's history, for its members only. Someone who joined late sees all of it:
     * they can already see every expense, so hiding how they got there protects nothing.
     */
    @Transactional(readOnly = true)
    public ActivityFeed forGroup(GroupId groupId, UserId caller, Optional<PageCursor> after, int limit) {
        Page.requireValidLimit(limit);
        Group group = groups.findByIdForMember(groupId, caller)
                .orElseThrow(() -> new GroupNotFoundException(groupId));
        Page<Activity> page = pageOf(activity.findPage(group.id(), after, limit + 1), limit);
        return new ActivityFeed(page, Map.of(group.id(), group.name()));
    }

    /**
     * Everything in the groups the caller is in now, newest first. Fan-out on read: one
     * {@code IN (...)} query at read time, rather than copying each entry into every
     * member's inbox when it is written. People are in a handful of groups, so the read
     * stays cheap and each write stays one row.
     */
    @Transactional(readOnly = true)
    public ActivityFeed forUser(UserId caller, Optional<PageCursor> after, int limit) {
        Page.requireValidLimit(limit);
        List<Group> mine = groups.findAllForMember(caller);
        if (mine.isEmpty()) {
            return new ActivityFeed(new Page<>(List.of(), Optional.empty()), Map.of());
        }
        Map<GroupId, GroupName> names = mine.stream().collect(Collectors.toMap(Group::id, Group::name));
        Page<Activity> page = pageOf(activity.findPageAcross(names.keySet(), after, limit + 1), limit);
        return new ActivityFeed(page, names);
    }

    private static Page<Activity> pageOf(List<Activity> found, int limit) {
        return Page.fromOneExtra(found, limit, entry -> new PageCursor(entry.at(), entry.id().value()));
    }
}
