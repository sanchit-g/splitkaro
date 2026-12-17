package com.splitter.application;

import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MembershipServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");
    private static final UserId ALICE = UserId.of(1);
    private static final UserId BOB = UserId.of(2);
    private static final UserId CARL = UserId.of(3);

    private InMemoryGroupRepository groups;
    private MembershipService service;
    private Group group;

    @BeforeEach
    void setUp() {
        groups = new InMemoryGroupRepository();
        service = new MembershipService(groups);
        group = groups.create(GroupName.of("Goa Trip"), ALICE, NOW);
        group = groups.save(group.withMember(BOB, NOW.plusSeconds(60)));
    }

    @Test
    @DisplayName("a member can leave")
    void memberLeaves() {
        service.leave(group.id(), BOB);

        assertThat(groups.findByIdForMember(group.id(), BOB)).isEmpty();
        assertThat(groups.findByIdForMember(group.id(), ALICE)).isPresent();
    }

    @Test
    @DisplayName("the creator cannot leave their own group")
    void creatorCannotLeave() {
        assertThatThrownBy(() -> service.leave(group.id(), ALICE))
                .isInstanceOf(CannotRemoveCreatorException.class);

        assertThat(groups.findByIdForMember(group.id(), ALICE)).isPresent();
    }

    @Test
    @DisplayName("someone outside the group is told it does not exist")
    void outsiderCannotLeave() {
        assertThatThrownBy(() -> service.leave(group.id(), CARL))
                .isInstanceOf(GroupNotFoundException.class);
    }

    @Test
    @DisplayName("the creator can remove a member")
    void creatorRemovesMember() {
        service.remove(group.id(), ALICE, BOB);

        assertThat(groups.findByIdRegardlessOfMembership(group.id()).orElseThrow().isMember(BOB))
                .isFalse();
    }

    @Test
    @DisplayName("a member cannot remove another member")
    void memberCannotRemove() {
        groups.save(groups.findByIdRegardlessOfMembership(group.id()).orElseThrow()
                .withMember(CARL, NOW));

        assertThatThrownBy(() -> service.remove(group.id(), BOB, CARL))
                .isInstanceOf(NotGroupCreatorException.class);
    }

    @Test
    @DisplayName("the creator cannot remove themselves this way either")
    void creatorCannotRemoveThemselves() {
        assertThatThrownBy(() -> service.remove(group.id(), ALICE, ALICE))
                .isInstanceOf(CannotRemoveCreatorException.class);
    }

    @Test
    @DisplayName("removing somebody who is not in the group says so")
    void removingNonMember() {
        assertThatThrownBy(() -> service.remove(group.id(), ALICE, CARL))
                .isInstanceOf(NotAMemberException.class);
    }

    @Test
    @DisplayName("an outsider removing is told the group does not exist")
    void outsiderCannotRemove() {
        assertThatThrownBy(() -> service.remove(group.id(), CARL, BOB))
                .isInstanceOf(GroupNotFoundException.class);
    }

    @Test
    @DisplayName("leaving a group that does not exist is not found")
    void leavingMissingGroup() {
        assertThatThrownBy(() -> service.leave(GroupId.of(999), ALICE))
                .isInstanceOf(GroupNotFoundException.class);
    }
}
