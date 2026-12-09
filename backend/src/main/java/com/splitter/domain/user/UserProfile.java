package com.splitter.domain.user;

/**
 * The details a provider tells us about a user. Unlike their {@link ExternalIdentity} these
 * can change — a new photo, a changed display name — so they are refreshed on each sign-in.
 */
public record UserProfile(String name, String email, String avatarUrl) {

    public UserProfile {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name must not be blank");
        }
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email must not be blank");
        }
        name = name.strip();
        email = email.strip().toLowerCase();
        avatarUrl = avatarUrl == null || avatarUrl.isBlank() ? null : avatarUrl.strip();
    }
}
