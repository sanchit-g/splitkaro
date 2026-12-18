package com.splitter.web;

import com.splitter.application.ExpenseCursor;
import com.splitter.domain.ExpenseId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExpenseCursorCodecTest {

    @Test
    void roundTripsToTheMicrosecond() {
        ExpenseCursor cursor = new ExpenseCursor(Instant.parse("2026-03-01T10:00:00.123456Z"), ExpenseId.of(42));

        assertThat(ExpenseCursorCodec.decode(ExpenseCursorCodec.encode(cursor))).isEqualTo(cursor);
    }

    @Test
    void isUrlSafe() {
        ExpenseCursor cursor = new ExpenseCursor(Instant.parse("2026-03-01T10:00:00.999999Z"), ExpenseId.of(Long.MAX_VALUE));

        assertThat(ExpenseCursorCodec.encode(cursor)).matches("[A-Za-z0-9_-]+");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not base64!", "bm9jb2xvbg", "YWJjOjEyMw", "MTIzOi0x"})
    void rejectsAnythingItDidNotProduceAsIllegalArgument(String token) {
        // in order: empty, bad alphabet, "nocolon", "abc:123", "123:-1"
        assertThatThrownBy(() -> ExpenseCursorCodec.decode(token)).isInstanceOf(IllegalArgumentException.class);
    }
}
