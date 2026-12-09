package com.splitter.infrastructure.security;

import com.splitter.application.UserProvisioningService;
import com.splitter.domain.user.AuthProvider;
import com.splitter.domain.user.ExternalIdentity;
import com.splitter.domain.user.User;
import com.splitter.domain.user.UserProfile;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;

/**
 * The one place that knows both Google and this app.
 *
 * <p>Spring has already verified the id token by the time this runs; the job here is to turn
 * the claims into an {@link ExternalIdentity} and {@link UserProfile} and hand them to the
 * application layer, which decides what that means.
 */
@Service
class AppOidcUserService extends OidcUserService {

    private static final String MISSING_EMAIL = "missing_email";

    private final UserProvisioningService provisioning;

    AppOidcUserService(UserProvisioningService provisioning) {
        this.provisioning = provisioning;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser oidcUser = super.loadUser(userRequest);

        AuthProvider provider =
                AuthProvider.fromRegistrationId(userRequest.getClientRegistration().getRegistrationId());
        User user = provisioning.signIn(
                new ExternalIdentity(provider, oidcUser.getSubject()),
                profileOf(oidcUser));

        return new AppPrincipal(user.id(), oidcUser);
    }

    private UserProfile profileOf(OidcUser oidcUser) {
        String email = oidcUser.getEmail();
        if (email == null || email.isBlank()) {
            // Without an email we cannot show who a share belongs to, so stop here rather
            // than create a half-identified user.
            throw new OAuth2AuthenticationException(
                    new OAuth2Error(MISSING_EMAIL, "Your Google account did not share an email address", null));
        }

        String name = oidcUser.getFullName();
        if (name == null || name.isBlank()) {
            name = email;
        }
        return new UserProfile(name, email, oidcUser.getPicture());
    }
}
