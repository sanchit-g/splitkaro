package com.splitter.web;

import com.splitter.application.PageCursor;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;

/**
 * Turns a page cursor into the opaque string a client passes back, and back again.
 *
 * <p>Opaque on purpose: clients must treat it as a token, not build one, so the encoding
 * can change without breaking them. It is not a secret and is not signed — a tampered
 * cursor can only move the caller's own view of a group they are already in.
 */
final class CursorCodec {

    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

    private CursorCodec() {
    }

    static String encode(PageCursor cursor) {
        long micros = ChronoUnit.MICROS.between(Instant.EPOCH, cursor.createdAt());
        String plain = micros + ":" + cursor.id();
        return ENCODER.encodeToString(plain.getBytes(StandardCharsets.UTF_8));
    }

    /** @throws IllegalArgumentException if the text is not a cursor this codec produced */
    static PageCursor decode(String token) {
        try {
            String plain = new String(DECODER.decode(token), StandardCharsets.UTF_8);
            int colon = plain.indexOf(':');
            if (colon < 0) {
                throw new IllegalArgumentException("Not a cursor");
            }
            long micros = Long.parseLong(plain.substring(0, colon));
            long id = Long.parseLong(plain.substring(colon + 1));
            return new PageCursor(Instant.EPOCH.plus(micros, ChronoUnit.MICROS), id);
        } catch (IllegalArgumentException e) {
            // NumberFormatException and Base64 errors are both IllegalArgumentExceptions.
            throw new IllegalArgumentException("Not a valid cursor", e);
        }
    }
}
