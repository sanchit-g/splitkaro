package com.splitter.domain.group;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GroupNameTest {

    @Test
    @DisplayName("keeps the name it is given")
    void keepsTheName() {
        assertThat(GroupName.of("Goa Trip").value()).isEqualTo("Goa Trip");
    }

    @Test
    @DisplayName("trims surrounding whitespace, because people paste names in")
    void trims() {
        assertThat(GroupName.of("  Flat 4B \n").value()).isEqualTo("Flat 4B");
    }

    @Test
    @DisplayName("leaves inner spacing alone")
    void keepsInnerSpacing() {
        assertThat(GroupName.of("Goa  Trip 2026").value()).isEqualTo("Goa  Trip 2026");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t", "\n   "})
    @DisplayName("rejects a blank name")
    void rejectsBlank(String blank) {
        assertThatThrownBy(() -> GroupName.of(blank))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("blank");
    }

    @Test
    @DisplayName("accepts a name of exactly the maximum length")
    void acceptsMaximumLength() {
        String longest = "x".repeat(GroupName.MAX_LENGTH);
        assertThat(GroupName.of(longest).value()).hasSize(GroupName.MAX_LENGTH);
    }

    @Test
    @DisplayName("rejects a name longer than the maximum, which the column could not hold")
    void rejectsTooLong() {
        String tooLong = "x".repeat(GroupName.MAX_LENGTH + 1);
        assertThatThrownBy(() -> GroupName.of(tooLong))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(String.valueOf(GroupName.MAX_LENGTH));
    }

    @Test
    @DisplayName("measures length after trimming, not before")
    void measuresAfterTrimming() {
        String padded = "  " + "x".repeat(GroupName.MAX_LENGTH) + "  ";
        assertThat(GroupName.of(padded).value()).hasSize(GroupName.MAX_LENGTH);
    }
}
