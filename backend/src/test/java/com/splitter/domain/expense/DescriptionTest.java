package com.splitter.domain.expense;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DescriptionTest {

    @Test
    void trimsSurroundingWhitespace() {
        assertThat(Description.of("  Dinner  ").value()).isEqualTo("Dinner");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "\t\n"})
    void rejectsBlank(String value) {
        assertThatThrownBy(() -> Description.of(value)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void acceptsExactlyTheMaximumLength() {
        assertThat(Description.of("a".repeat(Description.MAX_LENGTH)).value()).hasSize(Description.MAX_LENGTH);
    }

    @Test
    void rejectsOneOverTheMaximumLength() {
        assertThatThrownBy(() -> Description.of("a".repeat(Description.MAX_LENGTH + 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void measuresLengthAfterTrimming() {
        String padded = "  " + "a".repeat(Description.MAX_LENGTH) + "  ";
        assertThat(Description.of(padded).value()).hasSize(Description.MAX_LENGTH);
    }
}
