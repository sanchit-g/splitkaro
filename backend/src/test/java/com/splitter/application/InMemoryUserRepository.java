package com.splitter.application;

import com.splitter.application.port.UserRepository;
import com.splitter.domain.UserId;
import com.splitter.domain.user.ExternalIdentity;
import com.splitter.domain.user.User;
import com.splitter.domain.user.UserProfile;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * A working stand-in for the real repository. A fake rather than a mock, so the tests say
 * what should happen rather than which methods were called.
 */
class InMemoryUserRepository implements UserRepository {

    private final Map<Long, User> usersById = new LinkedHashMap<>();
    private long nextId = 1;
    private int writes;

    @Override
    public Optional<User> findBy(ExternalIdentity identity) {
        return usersById.values().stream()
                .filter(user -> user.identity().equals(identity))
                .findFirst();
    }

    @Override
    public Optional<User> findById(UserId id) {
        return Optional.ofNullable(usersById.get(id.value()));
    }

    @Override
    public User create(ExternalIdentity identity, UserProfile profile) {
        User user = new User(UserId.of(nextId++), identity, profile);
        usersById.put(user.id().value(), user);
        writes++;
        return user;
    }

    @Override
    public User updateProfile(UserId id, UserProfile profile) {
        User updated = findById(id)
                .orElseThrow(() -> new IllegalStateException("No user with id " + id))
                .withProfile(profile);
        usersById.put(id.value(), updated);
        writes++;
        return updated;
    }

    int size() {
        return usersById.size();
    }

    /** How many times anything was stored, so tests can show a no-op sign-in writes nothing. */
    int writes() {
        return writes;
    }
}
