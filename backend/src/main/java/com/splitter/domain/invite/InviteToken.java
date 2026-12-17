package com.splitter.domain.invite;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * The secret in an invite link.
 *
 * <p>Only the hash is ever stored. The token itself exists for as long as it takes to put it
 * in a link and hand it to the person being invited; a database dump therefore contains no
 * working invitations. This is the same reasoning that applies to passwords, and it is far
 * cheaper to do now than to retrofit once links are in circulation.
 *
 * <p>A plain SHA-256, with no salt or work factor, is deliberate: the input is 256 bits of
 * randomness from {@link SecureRandom}, so there is no dictionary to attack and nothing for
 * a slow hash to buy.
 */
public record InviteToken(String value) {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int BYTES = 32;

    public InviteToken {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Invite token must not be blank");
        }
    }

    public static InviteToken generate() {
        byte[] bytes = new byte[BYTES];
        RANDOM.nextBytes(bytes);
        return new InviteToken(Base64.getUrlEncoder().withoutPadding().encodeToString(bytes));
    }

    public static InviteToken of(String value) {
        return new InviteToken(value);
    }

    /** The hex SHA-256 of a raw token, for looking one up without ever storing it. */
    public static String hashOf(String rawToken) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha256.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required by every Java platform", e);
        }
    }

    public String hash() {
        return hashOf(value);
    }

    /** Whether this token is the one behind a stored hash, compared without leaking timing. */
    public boolean matches(String storedHash) {
        if (storedHash == null) {
            return false;
        }
        return MessageDigest.isEqual(
                hash().getBytes(StandardCharsets.UTF_8),
                storedHash.getBytes(StandardCharsets.UTF_8));
    }

    /** Masked: the token is a secret and must never reach a log line. */
    @Override
    public String toString() {
        return "InviteToken[hidden]";
    }
}
