package com.splitter.domain.invite;

import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InviteTest {

    private static final GroupId GROUP = GroupId.of(3);
    private static final UserId CREATOR = UserId.of(1);
    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");

    @Test
    @DisplayName("stores the hash of the token, never the token")
    void storesOnlyTheHash() {
        InviteToken token = InviteToken.generate();

        Invite invite = Invite.neverExpiring(GROUP, token, CREATOR, NOW);

        assertThat(invite.tokenHash()).isEqualTo(token.hash()).isNotEqualTo(token.value());
        assertThat(invite.toString()).doesNotContain(token.value());
    }

    @Test
    @DisplayName("accepts the token it was made from")
    void acceptsItsOwnToken() {
        InviteToken token = InviteToken.generate();

        assertThat(Invite.neverExpiring(GROUP, token, CREATOR, NOW).accepts(token)).isTrue();
    }

    @Test
    @DisplayName("rejects any other token")
    void rejectsOtherTokens() {
        Invite invite = Invite.neverExpiring(GROUP, InviteToken.generate(), CREATOR, NOW);

        assertThat(invite.accepts(InviteToken.generate())).isFalse();
    }

    @Test
    @DisplayName("an invite without an expiry never expires")
    void neverExpires() {
        Invite invite = Invite.neverExpiring(GROUP, InviteToken.generate(), CREATOR, NOW);

        assertThat(invite.expiry()).isEmpty();
        assertThat(invite.isExpired(NOW.plusSeconds(10_000_000))).isFalse();
    }

    @Test
    @DisplayName("an invite with an expiry is live before it and expired from it onwards")
    void expiresAtTheGivenInstant() {
        Instant expiry = NOW.plusSeconds(3600);
        Invite invite = new Invite(GROUP, "abc", CREATOR, NOW, expiry);

        assertThat(invite.isExpired(expiry.minusMillis(1))).isFalse();
        assertThat(invite.isExpired(expiry)).isTrue();
        assertThat(invite.isExpired(expiry.plusSeconds(1))).isTrue();
    }

    @Test
    @DisplayName("an invite cannot expire before it was created")
    void rejectsExpiryBeforeCreation() {
        assertThatThrownBy(() -> new Invite(GROUP, "abc", CREATOR, NOW, NOW.minusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("expire");
    }

    @Test
    @DisplayName("an invite needs a token hash")
    void rejectsBlankHash() {
        assertThatThrownBy(() -> new Invite(GROUP, " ", CREATOR, NOW, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
    }
}
