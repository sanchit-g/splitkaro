package com.splitter.application;

import com.splitter.domain.activity.ActivityDetails;
import com.splitter.domain.activity.ActivityType;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.invite.Invite;
import com.splitter.domain.invite.InviteToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InviteServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");
    private static final UserId ALICE = UserId.of(1);
    private static final UserId BOB = UserId.of(2);
    private static final UserId CARL = UserId.of(3);

    private InMemoryGroupRepository groups;
    private InMemoryInviteRepository invites;
    private InMemoryActivityLog activity;
    private InviteService service;
    private Group group;

    @BeforeEach
    void setUp() {
        groups = new InMemoryGroupRepository();
        invites = new InMemoryInviteRepository();
        activity = new InMemoryActivityLog();
        service = new InviteService(groups, invites, activity, TransactionOperations.withoutTransaction(),
                Clock.fixed(NOW, ZoneOffset.UTC));
        group = groups.create(GroupName.of("Goa Trip"), ALICE, NOW);
    }

    @Nested
    @DisplayName("issuing")
    class Issuing {

        @Test
        @DisplayName("a member gets a link for their group")
        void memberGetsALink() {
            InviteLink link = service.issue(group.id(), ALICE);

            assertThat(link.group()).isEqualTo(group.id());
            assertThat(link.token().value()).isNotBlank();
        }

        @Test
        @DisplayName("only the hash is stored, so the token cannot be read back")
        void storesOnlyTheHash() {
            InviteLink link = service.issue(group.id(), ALICE);

            Invite stored = invites.findByGroup(group.id()).orElseThrow();
            assertThat(stored.tokenHash()).isEqualTo(link.token().hash());
            assertThat(stored.tokenHash()).isNotEqualTo(link.token().value());
        }

        @Test
        @DisplayName("any member may invite, not only the creator")
        void anyMemberMayInvite() {
            groups.save(group.withMember(BOB, NOW));

            assertThat(service.issue(group.id(), BOB).token().value()).isNotBlank();
        }

        @Test
        @DisplayName("an outsider is told the group does not exist")
        void outsiderCannotInvite() {
            assertThatThrownBy(() -> service.issue(group.id(), CARL))
                    .isInstanceOf(GroupNotFoundException.class);
        }

        @Test
        @DisplayName("issuing again replaces the link, and the old one stops working")
        void issuingReplacesTheOldLink() {
            InviteToken first = service.issue(group.id(), ALICE).token();
            InviteToken second = service.issue(group.id(), ALICE).token();

            assertThat(invites.size()).isEqualTo(1);
            assertThat(second.value()).isNotEqualTo(first.value());
            assertThatThrownBy(() -> service.accept(first, BOB))
                    .isInstanceOf(InviteNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("revoking")
    class Revoking {

        @Test
        @DisplayName("a revoked link stops working")
        void revokedLinkStopsWorking() {
            InviteToken token = service.issue(group.id(), ALICE).token();

            service.revoke(group.id(), ALICE);

            assertThatThrownBy(() -> service.accept(token, BOB))
                    .isInstanceOf(InviteNotFoundException.class);
        }

        @Test
        @DisplayName("an outsider cannot revoke")
        void outsiderCannotRevoke() {
            service.issue(group.id(), ALICE);

            assertThatThrownBy(() -> service.revoke(group.id(), CARL))
                    .isInstanceOf(GroupNotFoundException.class);
            assertThat(invites.size()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("previewing")
    class Previewing {

        @Test
        @DisplayName("shows the group name and how many people are in it")
        void showsNameAndCount() {
            groups.save(group.withMember(BOB, NOW));
            InviteToken token = service.issue(group.id(), ALICE).token();

            InvitePreview preview = service.preview(token);

            assertThat(preview.groupName().value()).isEqualTo("Goa Trip");
            assertThat(preview.memberCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("an unknown token previews nothing")
        void unknownToken() {
            assertThatThrownBy(() -> service.preview(InviteToken.generate()))
                    .isInstanceOf(InviteNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("accepting")
    class Accepting {

        @Test
        @DisplayName("the holder of a link joins the group")
        void joins() {
            InviteToken token = service.issue(group.id(), ALICE).token();

            Group joined = service.accept(token, BOB);

            assertThat(joined.isMember(BOB)).isTrue();
            assertThat(groups.findByIdForMember(group.id(), BOB)).isPresent();
        }

        @Test
        @DisplayName("the join time comes from the clock")
        void stampsJoinTime() {
            InviteToken token = service.issue(group.id(), ALICE).token();

            Group joined = service.accept(token, BOB);

            assertThat(joined.members()).anySatisfy(member -> {
                assertThat(member.user()).isEqualTo(BOB);
                assertThat(member.joinedAt()).isEqualTo(NOW);
            });
        }

        @Test
        @DisplayName("opening the same link twice is not an error")
        void acceptingTwiceIsIdempotent() {
            InviteToken token = service.issue(group.id(), ALICE).token();
            service.accept(token, BOB);

            Group again = service.accept(token, BOB);

            assertThat(again.memberCount()).isEqualTo(2);
        }

        @Test
        @DisplayName("a link stays usable after somebody joins, so a group can be shared once")
        void linkIsReusableByOthers() {
            InviteToken token = service.issue(group.id(), ALICE).token();
            service.accept(token, BOB);

            Group afterCarl = service.accept(token, CARL);

            assertThat(afterCarl.isMember(BOB)).isTrue();
            assertThat(afterCarl.isMember(CARL)).isTrue();
        }

        @Test
        @DisplayName("an unknown token is refused")
        void unknownTokenRefused() {
            assertThatThrownBy(() -> service.accept(InviteToken.generate(), BOB))
                    .isInstanceOf(InviteNotFoundException.class);
        }

        @Test
        @DisplayName("an expired link is refused, and says so")
        void expiredTokenRefused() {
            InviteToken token = InviteToken.generate();
            invites.replaceForGroup(new Invite(
                    group.id(), token.hash(), ALICE, NOW.minusSeconds(7200), NOW.minusSeconds(3600)));

            assertThatThrownBy(() -> service.accept(token, BOB))
                    .isInstanceOf(InviteExpiredException.class);
        }

        @Test
        @DisplayName("a link whose group has vanished is refused")
        void danglingInviteRefused() {
            InviteToken token = InviteToken.generate();
            invites.replaceForGroup(
                    Invite.neverExpiring(com.splitter.domain.GroupId.of(999), token, ALICE, NOW));

            assertThatThrownBy(() -> service.accept(token, BOB))
                    .isInstanceOf(InviteNotFoundException.class);
        }
    }

    @Nested
    @DisplayName("activity")
    class Logging {

        @Test
        @DisplayName("joining logs the joiner as the actor")
        void joiningIsLogged() {
            InviteLink link = service.issue(group.id(), ALICE);

            service.accept(link.token(), BOB);

            assertThat(activity.all()).singleElement().satisfies(entry -> {
                assertThat(entry.group()).isEqualTo(group.id());
                assertThat(entry.actor()).isEqualTo(BOB);
                assertThat(entry.details()).isEqualTo(new ActivityDetails.MemberJoined());
                assertThat(entry.at()).isEqualTo(NOW);
            });
        }

        @Test
        @DisplayName("opening the link again does not log a second join")
        void secondAcceptIsNotLogged() {
            InviteLink link = service.issue(group.id(), ALICE);

            service.accept(link.token(), BOB);
            service.accept(link.token(), BOB);

            assertThat(activity.types()).containsExactly(ActivityType.MEMBER_JOINED);
        }

        @Test
        @DisplayName("issuing and revoking links is not group history")
        void linksAreNotLogged() {
            service.issue(group.id(), ALICE);
            service.revoke(group.id(), ALICE);

            assertThat(activity.all()).isEmpty();
        }
    }
}
