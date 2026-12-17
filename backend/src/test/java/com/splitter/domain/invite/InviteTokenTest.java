package com.splitter.domain.invite;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InviteTokenTest {

    @Test
    @DisplayName("every generated token is different")
    void generatesDistinctTokens() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1_000; i++) {
            seen.add(InviteToken.generate().value());
        }
        assertThat(seen).hasSize(1_000);
    }

    @Test
    @DisplayName("a token is URL-safe, so it can live in a link")
    void isUrlSafe() {
        assertThat(InviteToken.generate().value()).matches("[A-Za-z0-9_-]+");
    }

    @Test
    @DisplayName("a token is long enough that guessing one is hopeless")
    void isLongEnough() {
        assertThat(InviteToken.generate().value()).hasSizeGreaterThanOrEqualTo(32);
    }

    @Test
    @DisplayName("the hash is 64 hex characters, which is what the column stores")
    void hashIsHex() {
        assertThat(InviteToken.generate().hash()).matches("[0-9a-f]{64}");
    }

    @Test
    @DisplayName("the same token always hashes to the same value, so it can be looked up")
    void hashIsStable() {
        InviteToken token = InviteToken.generate();

        assertThat(token.hash()).isEqualTo(InviteToken.of(token.value()).hash());
    }

    @Test
    @DisplayName("different tokens hash differently")
    void differentTokensDifferentHashes() {
        assertThat(InviteToken.generate().hash()).isNotEqualTo(InviteToken.generate().hash());
    }

    @Test
    @DisplayName("hashing a raw string matches hashing the token it came from")
    void hashOfMatchesToken() {
        InviteToken token = InviteToken.generate();

        assertThat(InviteToken.hashOf(token.value())).isEqualTo(token.hash());
    }

    @Test
    @DisplayName("a token recognises its own stored hash and nothing else")
    void matchesOnlyItsOwnHash() {
        InviteToken token = InviteToken.generate();

        assertThat(token.matches(token.hash())).isTrue();
        assertThat(token.matches(InviteToken.generate().hash())).isFalse();
        assertThat(token.matches(null)).isFalse();
        assertThat(token.matches("not a hash")).isFalse();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "\t"})
    @DisplayName("rejects a blank token")
    void rejectsBlank(String blank) {
        assertThatThrownBy(() -> InviteToken.of(blank))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
    }

    @Test
    @DisplayName("the value is never printed, so it cannot leak into a log line")
    void doesNotPrintTheSecret() {
        InviteToken token = InviteToken.generate();

        assertThat(token.toString()).doesNotContain(token.value());
    }
}
