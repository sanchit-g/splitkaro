package com.splitter.application;

/** The token presented matches no invitation. Deliberately says no more than that. */
public class InviteNotFoundException extends RuntimeException {

    public InviteNotFoundException() {
        super("That invite link is not valid");
    }
}
