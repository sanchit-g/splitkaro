package com.splitter.infrastructure.security;

import com.splitter.domain.UserId;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/**
 * The signed-in user as Spring Security holds them: Google's token plus this app's user id.
 *
 * <p>Only the id is kept, not the whole user. It keeps the session small and serialisable
 * (so moving sessions to Redis or JDBC later changes nothing here), and means a renamed user
 * is current on their next request rather than after their next sign-in.
 */
public final class AppPrincipal extends DefaultOidcUser {

    private final long userId;

    public AppPrincipal(UserId userId, OidcUser delegate) {
        super(delegate.getAuthorities(), delegate.getIdToken(), delegate.getUserInfo(),
                StandardClaimNames.SUB);
        this.userId = userId.value();
    }

    public UserId userId() {
        return UserId.of(userId);
    }
}
