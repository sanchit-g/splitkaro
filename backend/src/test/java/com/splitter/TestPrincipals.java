package com.splitter;

import com.splitter.application.port.UserRepository;
import com.splitter.domain.user.AuthProvider;
import com.splitter.domain.user.ExternalIdentity;
import com.splitter.domain.user.User;
import com.splitter.domain.user.UserProfile;
import com.splitter.infrastructure.security.AppPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Signed-in people for the integration tests. Google is never called: a principal is built
 * directly from a stored user, exactly as {@code AppOidcUserService} would have built it.
 */
final class TestPrincipals {

    private static final AtomicLong COUNTER = new AtomicLong();

    private TestPrincipals() {
    }

    /** Stores a user with a unique provider subject, so tests never collide in the database. */
    static User signUp(UserRepository users, String name) {
        long n = COUNTER.incrementAndGet();
        String slug = name.toLowerCase().replaceAll("[^a-z]", "") + n;
        return users.create(
                new ExternalIdentity(AuthProvider.GOOGLE, "google-sub-" + slug + "-" + System.nanoTime()),
                new UserProfile(name, slug + "@example.test", "https://example.test/" + slug + ".png"));
    }

    static AppPrincipal principalFor(User user) {
        OidcIdToken idToken = new OidcIdToken("id-token", Instant.now(), Instant.now().plusSeconds(300),
                Map.of(StandardClaimNames.SUB, user.identity().subject(),
                        StandardClaimNames.EMAIL, user.profile().email()));
        OidcUser delegate = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("OIDC_USER")), idToken, StandardClaimNames.SUB);
        return new AppPrincipal(user.id(), delegate);
    }
}
