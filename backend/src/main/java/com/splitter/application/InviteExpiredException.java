package com.splitter.application;

/**
 * The invitation exists but its time has passed. Said plainly, unlike a wrong token:
 * the holder of an expired link already knows the group exists, so there is nothing left
 * to protect and a clear message saves them guessing.
 */
public class InviteExpiredException extends RuntimeException {

    public InviteExpiredException() {
        super("That invite link has expired");
    }
}
