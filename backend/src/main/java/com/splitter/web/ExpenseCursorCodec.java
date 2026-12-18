package com.splitter.web;

import com.splitter.application.ExpenseCursor;
import com.splitter.domain.ExpenseId;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;

/**
 * Turns a cursor into the opaque string a client passes back, and back again.
 *
 * <p>Opaque on purpose: clients must treat it as a token, not build one, so the encoding
 * can change without breaking them. It is not a secret and is not signed — a tampered
 * cursor can only move the caller's own view of a group they are already in.
 */
final class ExpenseCursorCodec {

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private ExpenseCursorCodec() {
    }

    static String encode(ExpenseCursor cursor) {
        long micros = ChronoUnit.MICROS.between(Instant.EPOCH, cursor.createdAt());
        String plain = micros + ":" + cursor.id().value();
        return ENCODER.encodeToString(plain.getBytes(StandardCharsets.UTF_8));
    }

    /** @throws IllegalArgumentException if the text is not a cursor this codec produced */
    static ExpenseCursor decode(String token) {
        try {
            String plain = new String(DECODER.decode(token), StandardCharsets.UTF_8);
            int colon = plain.indexOf(':');
            if (colon < 0) {
                throw new IllegalArgumentException("Not a cursor");
            }
            long micros = Long.parseLong(plain.substring(0, colon));
            long id = Long.parseLong(plain.substring(colon + 1));
            return new ExpenseCursor(Instant.EPOCH.plus(micros, ChronoUnit.MICROS), ExpenseId.of(id));
        } catch (IllegalArgumentException e) {
            // NumberFormatException and Base64 errors are both IllegalArgumentExceptions.
            throw new IllegalArgumentException("Not a valid cursor", e);
        }
    }
}
