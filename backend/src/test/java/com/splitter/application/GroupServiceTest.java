package com.splitter.application;

import com.splitter.domain.activity.ActivityDetails;
import com.splitter.domain.activity.ActivityType;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GroupServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");
    private static final UserId ALICE = UserId.of(1);
    private static final UserId BOB = UserId.of(2);

    private InMemoryGroupRepository groups;
    private InMemoryActivityLog activity;
    private GroupService service;

    @BeforeEach
    void setUp() {
        groups = new InMemoryGroupRepository();
        activity = new InMemoryActivityLog();
        service = new GroupService(groups, activity, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Nested
    @DisplayName("creating")
    class Creating {

        @Test
        @DisplayName("a new group has its creator as the only member")
        void createsWithCreatorAsMember() {
            Group group = service.create(ALICE, GroupName.of("Goa Trip"));

            assertThat(group.name().value()).isEqualTo("Goa Trip");
            assertThat(group.createdBy()).isEqualTo(ALICE);
            assertThat(group.members()).singleElement()
                    .satisfies(member -> assertThat(member.user()).isEqualTo(ALICE));
        }

        @Test
        @DisplayName("the join time comes from the clock, not from wall time")
        void stampsJoinTimeFromTheClock() {
            Group group = service.create(ALICE, GroupName.of("Goa Trip"));

            assertThat(group.members().getFirst().joinedAt()).isEqualTo(NOW);
        }
    }

    @Nested
    @DisplayName("reading")
    class Reading {

        @Test
        @DisplayName("lists only the groups the caller is in")
        void listsOnlyMine() {
            service.create(ALICE, GroupName.of("Mine"));
            service.create(BOB, GroupName.of("Theirs"));

            assertThat(service.listFor(ALICE)).singleElement()
                    .satisfies(group -> assertThat(group.name().value()).isEqualTo("Mine"));
        }

        @Test
        @DisplayName("someone in no groups gets an empty list, not an error")
        void emptyListForNewcomer() {
            assertThat(service.listFor(BOB)).isEmpty();
        }

        @Test
        @DisplayName("a member can read their group")
        void memberCanRead() {
            Group created = service.create(ALICE, GroupName.of("Goa Trip"));

            assertThat(service.get(created.id(), ALICE).id()).isEqualTo(created.id());
        }

        @Test
        @DisplayName("a non-member is told the group does not exist, not that it is forbidden")
        void nonMemberSeesNothing() {
            Group created = service.create(ALICE, GroupName.of("Goa Trip"));

            assertThatThrownBy(() -> service.get(created.id(), BOB))
                    .isInstanceOf(GroupNotFoundException.class);
        }

        @Test
        @DisplayName("a group that never existed fails the same way as one that is not yours")
        void missingGroupLooksIdentical() {
            Group created = service.create(ALICE, GroupName.of("Goa Trip"));
            GroupId missing = GroupId.of(created.id().value() + 1);

            String notMine = catchMessage(() -> service.get(created.id(), BOB));
            String notReal = catchMessage(() -> service.get(missing, BOB));

            assertThat(notMine).isEqualTo(notReal.replace(missing.toString(), created.id().toString()));
        }
    }

    @Nested
    @DisplayName("renaming")
    class Renaming {

        @Test
        @DisplayName("the creator can rename their group")
        void creatorRenames() {
            Group created = service.create(ALICE, GroupName.of("Goa Trip"));

            Group renamed = service.rename(created.id(), ALICE, GroupName.of("Goa 2026"));

            assertThat(renamed.name().value()).isEqualTo("Goa 2026");
            assertThat(service.get(created.id(), ALICE).name().value()).isEqualTo("Goa 2026");
        }

        @Test
        @DisplayName("renaming keeps the members")
        void renameKeepsMembers() {
            Group created = service.create(ALICE, GroupName.of("Goa Trip"));
            groups.save(created.withMember(BOB, NOW));

            Group renamed = service.rename(created.id(), ALICE, GroupName.of("Goa 2026"));

            assertThat(renamed.memberCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("a member who did not create the group cannot rename it")
        void memberCannotRename() {
            Group created = service.create(ALICE, GroupName.of("Goa Trip"));
            groups.save(created.withMember(BOB, NOW));

            assertThatThrownBy(() -> service.rename(created.id(), BOB, GroupName.of("Hijacked")))
                    .isInstanceOf(NotGroupCreatorException.class);
        }

        @Test
        @DisplayName("an outsider renaming is told the group does not exist")
        void outsiderCannotRename() {
            Group created = service.create(ALICE, GroupName.of("Goa Trip"));

            assertThatThrownBy(() -> service.rename(created.id(), BOB, GroupName.of("Hijacked")))
                    .isInstanceOf(GroupNotFoundException.class);
        }
    }

    private static String catchMessage(Runnable action) {
        try {
            action.run();
            return "";
        } catch (RuntimeException e) {
            return e.getMessage();
        }
    }

    @Test
    @DisplayName("creating two groups does not disturb the first")
    void twoGroupsCoexist() {
        service.create(ALICE, GroupName.of("One"));
        service.create(ALICE, GroupName.of("Two"));

        assertThat(service.listFor(ALICE)).extracting(group -> group.name().value())
                .containsExactlyInAnyOrderElementsOf(List.of("One", "Two"));
    }

    @Nested
    @DisplayName("activity")
    class Logging {

        @Test
        @DisplayName("creating a group logs it, by the creator, with its name")
        void creationIsLogged() {
            Group group = service.create(ALICE, GroupName.of("Goa Trip"));

            assertThat(activity.all()).singleElement().satisfies(entry -> {
                assertThat(entry.group()).isEqualTo(group.id());
                assertThat(entry.actor()).isEqualTo(ALICE);
                assertThat(entry.details()).isEqualTo(new ActivityDetails.GroupCreated(GroupName.of("Goa Trip")));
                assertThat(entry.at()).isEqualTo(NOW);
            });
        }

        @Test
        @DisplayName("a rename records the old and new name, under the group lock")
        void renameIsLoggedWithBothNames() {
            Group group = service.create(ALICE, GroupName.of("Goa Trip"));

            service.rename(group.id(), ALICE, GroupName.of("Goa 2026"));

            assertThat(activity.last().details())
                    .isEqualTo(new ActivityDetails.GroupRenamed(GroupName.of("Goa Trip"), GroupName.of("Goa 2026")));
            assertThat(groups.lockedGroups()).containsExactly(group.id());
        }

        @Test
        @DisplayName("renaming to the same name changes nothing and logs nothing")
        void sameNameIsNotAnEvent() {
            Group group = service.create(ALICE, GroupName.of("Goa Trip"));

            service.rename(group.id(), ALICE, GroupName.of("Goa Trip"));

            assertThat(activity.types()).containsExactly(ActivityType.GROUP_CREATED);
        }

        @Test
        @DisplayName("a refused rename logs nothing")
        void refusedRenameIsNotLogged() {
            Group group = service.create(ALICE, GroupName.of("Goa Trip"));
            groups.save(group.withMember(BOB, NOW));

            assertThatThrownBy(() -> service.rename(group.id(), BOB, GroupName.of("Mine")))
                    .isInstanceOf(NotGroupCreatorException.class);
            assertThat(activity.types()).containsExactly(ActivityType.GROUP_CREATED);
        }
    }
}
