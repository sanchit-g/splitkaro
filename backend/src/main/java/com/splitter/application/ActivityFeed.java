package com.splitter.application;

import com.splitter.domain.GroupId;
import com.splitter.domain.activity.Activity;
import com.splitter.domain.group.GroupName;

import java.util.Map;

/**
 * A page of activity plus the names of the groups it came from, read in the same
 * transaction so a screen showing "in Goa Trip" never has to look the group up again.
 */
public record ActivityFeed(Page<Activity> page, Map<GroupId, GroupName> groupNames) {

    public ActivityFeed {
        groupNames = Map.copyOf(groupNames);
    }
}
