package com.splitter.application.port;

import com.splitter.domain.user.User;

import java.util.Optional;

/**
 * Who is making the current request.
 *
 * <p>Lets controllers and services ask "who is this?" without knowing that the answer comes
 * from a Spring Security session carrying a Google token. Swapping the sign-in mechanism —
 * or standing a user up in a test — changes only the implementation.
 */
public interface CurrentUser {

    Optional<User> find();

    /**
     * @throws IllegalStateException if nobody is signed in; endpoints that call this are
     *                               behind authentication, so that would be a wiring bug
     */
    default User require() {
        return find().orElseThrow(() -> new IllegalStateException("No user is signed in"));
    }
}
