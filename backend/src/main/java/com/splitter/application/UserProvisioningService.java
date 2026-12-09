package com.splitter.application;

import com.splitter.application.port.UserRepository;
import com.splitter.domain.user.ExternalIdentity;
import com.splitter.domain.user.User;
import com.splitter.domain.user.UserProfile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns "someone just signed in with Google" into a user of this app.
 *
 * <p>Knows nothing about Google, OAuth or HTTP: it is handed an identity and a profile, and
 * decides whether that means creating someone or recognising them.
 */
@Service
public class UserProvisioningService {

    private final UserRepository users;

    public UserProvisioningService(UserRepository users) {
        this.users = users;
    }

    /**
     * Finds the user behind this identity, creating them on first sign-in. An existing
     * user's profile is refreshed when the provider reports something new, so a changed
     * name or photo follows them in.
     */
    @Transactional
    public User signIn(ExternalIdentity identity, UserProfile profile) {
        return users.findBy(identity)
                .map(existing -> refresh(existing, profile))
                .orElseGet(() -> users.create(identity, profile));
    }

    private User refresh(User existing, UserProfile profile) {
        if (existing.profile().equals(profile)) {
            return existing;
        }
        return users.updateProfile(existing.id(), profile);
    }
}
