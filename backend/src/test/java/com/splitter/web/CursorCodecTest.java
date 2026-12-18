package com.splitter.web;

import com.splitter.application.PageCursor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CursorCodecTest {

    @Test
    void roundTripsToTheMicrosecond() {
        PageCursor cursor = new PageCursor(Instant.parse("2026-03-01T10:00:00.123456Z"), 42);

        assertThat(CursorCodec.decode(CursorCodec.encode(cursor))).isEqualTo(cursor);
    }

    @Test
    void isUrlSafe() {
        PageCursor cursor = new PageCursor(Instant.parse("2026-03-01T10:00:00.999999Z"), Long.MAX_VALUE);

        assertThat(CursorCodec.encode(cursor)).matches("[A-Za-z0-9_-]+");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not base64!", "bm9jb2xvbg", "YWJjOjEyMw", "MTIzOi0x"})
    void rejectsAnythingItDidNotProduceAsIllegalArgument(String token) {
        // in order: empty, bad alphabet, "nocolon", "abc:123", "123:-1"
        assertThatThrownBy(() -> CursorCodec.decode(token)).isInstanceOf(IllegalArgumentException.class);
    }
}
