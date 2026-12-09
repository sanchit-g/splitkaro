package com.splitter.application.port;

import com.splitter.domain.UserId;
import com.splitter.domain.user.ExternalIdentity;
import com.splitter.domain.user.User;
import com.splitter.domain.user.UserProfile;

import java.util.Optional;

/**
 * Storage for users, as the application needs it. Implemented in infrastructure, so nothing
 * above this line knows whether users live in MySQL, in memory, or anywhere else.
 */
public interface UserRepository {

    Optional<User> findBy(ExternalIdentity identity);

    Optional<User> findById(UserId id);

    /** Stores a new user and returns them with the id they were given. */
    User create(ExternalIdentity identity, UserProfile profile);

    User updateProfile(UserId id, UserProfile profile);
}
