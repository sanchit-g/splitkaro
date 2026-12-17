package com.splitter.domain.group;

import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GroupTest {

    private static final GroupId GROUP = GroupId.of(7);
    private static final UserId CREATOR = UserId.of(1);
    private static final UserId FRIEND = UserId.of(2);
    private static final UserId STRANGER = UserId.of(99);
    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");

    private static Group newGroup() {
        return Group.createdBy(GROUP, GroupName.of("Goa Trip"), CREATOR, NOW);
    }

    @Test
    @DisplayName("the creator is a member from the moment the group exists")
    void creatorIsAMember() {
        Group group = newGroup();

        assertThat(group.isMember(CREATOR)).isTrue();
        assertThat(group.memberCount()).isEqualTo(1);
        assertThat(group.members()).singleElement()
                .satisfies(member -> {
                    assertThat(member.user()).isEqualTo(CREATOR);
                    assertThat(member.joinedAt()).isEqualTo(NOW);
                });
    }

    @Test
    @DisplayName("someone who never joined is not a member")
    void strangerIsNotAMember() {
        assertThat(newGroup().isMember(STRANGER)).isFalse();
    }

    @Test
    @DisplayName("adding a member leaves the original untouched")
    void addingAMemberDoesNotMutate() {
        Group original = newGroup();

        Group joined = original.withMember(FRIEND, NOW.plusSeconds(60));

        assertThat(joined.isMember(FRIEND)).isTrue();
        assertThat(joined.memberCount()).isEqualTo(2);
        assertThat(original.isMember(FRIEND)).isFalse();
        assertThat(original.memberCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("joining twice is rejected rather than silently duplicated")
    void rejectsDuplicateMember() {
        Group group = newGroup().withMember(FRIEND, NOW);

        assertThatThrownBy(() -> group.withMember(FRIEND, NOW.plusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already a member");
    }

    @Test
    @DisplayName("removing a member leaves everyone else in place")
    void removesAMember() {
        Group group = newGroup().withMember(FRIEND, NOW);

        Group afterLeaving = group.withoutMember(FRIEND);

        assertThat(afterLeaving.isMember(FRIEND)).isFalse();
        assertThat(afterLeaving.isMember(CREATOR)).isTrue();
        assertThat(group.isMember(FRIEND)).isTrue();
    }

    @Test
    @DisplayName("removing someone who is not a member is rejected")
    void rejectsRemovingNonMember() {
        assertThatThrownBy(() -> newGroup().withoutMember(STRANGER))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not a member");
    }

    @Test
    @DisplayName("the creator cannot leave, because a group with no owner has nobody to rename it")
    void rejectsRemovingTheCreator() {
        Group group = newGroup().withMember(FRIEND, NOW);

        assertThatThrownBy(() -> group.withoutMember(CREATOR))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("creator");
    }

    @Test
    @DisplayName("renaming keeps the members")
    void renames() {
        Group renamed = newGroup().withMember(FRIEND, NOW).withName(GroupName.of("Goa 2026"));

        assertThat(renamed.name().value()).isEqualTo("Goa 2026");
        assertThat(renamed.memberCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("the member list cannot be changed from outside")
    void membersAreUnmodifiable() {
        Group group = newGroup();

        assertThatThrownBy(() -> group.members().add(new Membership(STRANGER, NOW)))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    @DisplayName("a group must always have its creator among the members")
    void rejectsCreatorMissingFromMembers() {
        assertThatThrownBy(() -> new Group(GROUP, GroupName.of("Orphan"), CREATOR,
                java.util.List.of(new Membership(FRIEND, NOW))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("creator");
    }
}
