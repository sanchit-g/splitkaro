package com.splitter.application.port;

import com.splitter.application.PageCursor;
import com.splitter.domain.GroupId;
import com.splitter.domain.activity.Activity;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Reading feeds, newest first, paged by keyset on {@code (at, id)}. */
public interface ActivityQueries {

    /** Up to {@code limit} entries of one group, strictly older than {@code after} if given. */
    List<Activity> findPage(GroupId group, Optional<PageCursor> after, int limit);

    /**
     * As {@link #findPage}, merged across several groups in one query (fan-out on read).
     * An empty collection returns nothing.
     */
    List<Activity> findPageAcross(Collection<GroupId> groups, Optional<PageCursor> after, int limit);
}
