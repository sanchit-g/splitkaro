package com.splitter.application;

import com.splitter.domain.UserId;
import com.splitter.domain.activity.Activity;
import com.splitter.domain.activity.ActivityDetails.GroupCreated;
import com.splitter.domain.activity.ActivityDetails.MemberJoined;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ActivityServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");
    private static final UserId ASHA = UserId.of(1);
    private static final UserId BHARAT = UserId.of(2);
    private static final UserId MALLORY = UserId.of(9);

    private InMemoryGroupRepository groups;
    private InMemoryActivityLog log;
    private ActivityService service;
    private Group goa;
    private Group flat;

    @BeforeEach
    void setUp() {
        groups = new InMemoryGroupRepository();
        log = new InMemoryActivityLog();
        service = new ActivityService(groups, log);

        goa = groups.create(GroupName.of("Goa Trip"), ASHA, NOW);
        log.append(goa.id(), ASHA, new GroupCreated(goa.name()), NOW);
        flat = groups.create(GroupName.of("Flat"), BHARAT, NOW.plusSeconds(1));
        log.append(flat.id(), BHARAT, new GroupCreated(flat.name()), NOW.plusSeconds(1));
        groups.save(flat.withMember(ASHA, NOW.plusSeconds(2)));
        log.append(flat.id(), ASHA, new MemberJoined(), NOW.plusSeconds(2));
    }

    @Test
    @DisplayName("a group's feed is newest first and names the group")
    void groupFeed() {
        ActivityFeed feed = service.forGroup(flat.id(), BHARAT, Optional.empty(), 10);

        assertThat(feed.page().items()).extracting(Activity::actor).containsExactly(ASHA, BHARAT);
        assertThat(feed.groupNames()).containsEntry(flat.id(), GroupName.of("Flat")).hasSize(1);
        assertThat(feed.page().next()).isEmpty();
    }

    @Test
    @DisplayName("an outsider gets the same not-found as for a missing group")
    void outsiderCannotReadAGroupFeed() {
        assertThatThrownBy(() -> service.forGroup(goa.id(), MALLORY, Optional.empty(), 10))
                .isInstanceOf(GroupNotFoundException.class);
    }

    @Test
    @DisplayName("my feed merges every group I am in, newest first")
    void myFeedMergesGroups() {
        ActivityFeed feed = service.forUser(ASHA, Optional.empty(), 10);

        assertThat(feed.page().items()).extracting(Activity::group)
                .containsExactly(flat.id(), flat.id(), goa.id());
        assertThat(feed.groupNames()).containsOnlyKeys(goa.id(), flat.id());
    }

    @Test
    @DisplayName("my feed leaves out groups I am not in")
    void myFeedIsScopedToMyGroups() {
        ActivityFeed feed = service.forUser(BHARAT, Optional.empty(), 10);

        assertThat(feed.page().items()).extracting(Activity::group).containsOnly(flat.id());
    }

    @Test
    @DisplayName("someone in no groups gets an empty feed without a query")
    void emptyWhenInNoGroups() {
        ActivityFeed feed = service.forUser(MALLORY, Optional.empty(), 10);

        assertThat(feed.page().items()).isEmpty();
        assertThat(feed.page().next()).isEmpty();
    }

    @Test
    @DisplayName("pages follow each other without gaps or repeats, even within one instant")
    void pages() {
        for (int i = 0; i < 4; i++) {
            log.append(goa.id(), ASHA, new MemberJoined(), NOW.plusSeconds(10));
        }
        List<Activity> seen = new ArrayList<>();
        Optional<PageCursor> after = Optional.empty();
        do {
            ActivityFeed feed = service.forUser(ASHA, after, 2);
            seen.addAll(feed.page().items());
            after = feed.page().next();
        } while (after.isPresent());

        assertThat(seen).hasSize(7).doesNotHaveDuplicates();
        assertThat(seen).isEqualTo(service.forUser(ASHA, Optional.empty(), 100).page().items());
    }

    @Test
    void rejectsZeroLimit() {
        assertThatThrownBy(() -> service.forUser(ASHA, Optional.empty(), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
