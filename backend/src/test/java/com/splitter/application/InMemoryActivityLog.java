package com.splitter.application;

import com.splitter.application.port.ActivityLog;
import com.splitter.application.port.ActivityQueries;
import com.splitter.domain.ActivityId;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.activity.Activity;
import com.splitter.domain.activity.ActivityDetails;
import com.splitter.domain.activity.ActivityType;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Both sides of the feed in memory, so service tests can assert what each write logged. */
class InMemoryActivityLog implements ActivityLog, ActivityQueries {

    private static final Comparator<Activity> NEWEST_FIRST = Comparator
            .comparing(Activity::at).reversed()
            .thenComparing(activity -> activity.id().value(), Comparator.reverseOrder());

    private final List<Activity> entries = new ArrayList<>();
    private long nextId = 1;

    @Override
    public Activity append(GroupId group, UserId actor, ActivityDetails details, Instant at) {
        Activity activity = new Activity(ActivityId.of(nextId++), group, actor, details, at);
        entries.add(activity);
        return activity;
    }

    @Override
    public List<Activity> findPage(GroupId group, Optional<PageCursor> after, int limit) {
        return findPageAcross(List.of(group), after, limit);
    }

    @Override
    public List<Activity> findPageAcross(Collection<GroupId> groups, Optional<PageCursor> after, int limit) {
        return entries.stream()
                .filter(activity -> groups.contains(activity.group()))
                .filter(activity -> after.map(cursor -> isOlderThan(activity, cursor)).orElse(true))
                .sorted(NEWEST_FIRST)
                .limit(limit)
                .toList();
    }

    private static boolean isOlderThan(Activity activity, PageCursor cursor) {
        int byTime = activity.at().compareTo(cursor.createdAt());
        return byTime < 0 || (byTime == 0 && activity.id().value() < cursor.id());
    }

    /** Everything appended, oldest first. */
    List<Activity> all() {
        return List.copyOf(entries);
    }

    List<ActivityType> types() {
        return entries.stream().map(Activity::type).toList();
    }

    Activity last() {
        return entries.getLast();
    }
}
