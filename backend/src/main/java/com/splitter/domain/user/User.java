package com.splitter.domain.user;

import com.splitter.domain.UserId;

import java.util.Objects;

/** Someone who signs in to the app. */
public record User(UserId id, ExternalIdentity identity, UserProfile profile) {

    public User {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(identity, "identity must not be null");
        Objects.requireNonNull(profile, "profile must not be null");
    }

    public User withProfile(UserProfile updated) {
        return new User(id, identity, updated);
    }
}
