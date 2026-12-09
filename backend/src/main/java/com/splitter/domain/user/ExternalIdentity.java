package com.splitter.domain.user;

import java.util.Objects;

/**
 * How a user is recognised when they come back: the provider, plus that provider's own
 * stable id for them (Google's {@code sub} claim).
 *
 * <p>Deliberately not the email address. People change those, and two providers can report
 * the same one for different accounts.
 */
public record ExternalIdentity(AuthProvider provider, String subject) {

    public ExternalIdentity {
        Objects.requireNonNull(provider, "provider must not be null");
        if (subject == null || subject.isBlank()) {
            throw new IllegalArgumentException("Provider subject must not be blank");
        }
    }
}
