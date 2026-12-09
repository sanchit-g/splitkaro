package com.splitter;

import com.splitter.application.port.UserRepository;
import com.splitter.domain.user.AuthProvider;
import com.splitter.domain.user.ExternalIdentity;
import com.splitter.domain.user.User;
import com.splitter.domain.user.UserProfile;
import com.splitter.infrastructure.security.AppPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sign-in as the browser sees it. Google itself is never called: {@code oidcLogin()} stands
 * a signed-in session up directly, so these run offline and in CI.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class AuthIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    private User asha;

    @BeforeEach
    void signUpAsha() {
        asha = users.create(
                new ExternalIdentity(AuthProvider.GOOGLE, "google-sub-" + System.nanoTime()),
                new UserProfile("Asha Sharma", "asha@example.test", "https://example.test/asha.png"));
    }

    private AppPrincipal principalFor(User user) {
        OidcIdToken idToken = new OidcIdToken("id-token", Instant.now(), Instant.now().plusSeconds(300),
                Map.of(StandardClaimNames.SUB, user.identity().subject(),
                        StandardClaimNames.EMAIL, user.profile().email()));
        OidcUser delegate = new DefaultOidcUser(
                List.of(new SimpleGrantedAuthority("OIDC_USER")), idToken, StandardClaimNames.SUB);
        return new AppPrincipal(user.id(), delegate);
    }

    @Test
    void sendsAnUnknownVisitorToGoogle() throws Exception {
        mvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("https://accounts.google.com/**"));
    }

    @Test
    void answers401RatherThanRedirectingAnApiCall() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"));
    }

    @Test
    void reportsWhoIsSignedIn() throws Exception {
        mvc.perform(get("/api/me").with(oidcLogin().oidcUser(principalFor(asha))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(asha.id().value()))
                .andExpect(jsonPath("$.name").value("Asha Sharma"))
                .andExpect(jsonPath("$.email").value("asha@example.test"))
                .andExpect(jsonPath("$.avatarUrl").value("https://example.test/asha.png"));
    }

    @Test
    void readsTheUserBackSoAChangedNameShowsUpAtOnce() throws Exception {
        users.updateProfile(asha.id(), new UserProfile("Asha S", "asha@example.test", null));

        mvc.perform(get("/api/me").with(oidcLogin().oidcUser(principalFor(asha))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Asha S"));
    }

    @Test
    void signsTheUserOutAndClearsTheSessionCookie() throws Exception {
        mvc.perform(post("/api/logout")
                        .with(oidcLogin().oidcUser(principalFor(asha)))
                        .with(csrf()))
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("JSESSIONID", 0));
    }

    @Test
    void refusesALogoutWithoutACsrfToken() throws Exception {
        mvc.perform(post("/api/logout").with(oidcLogin().oidcUser(principalFor(asha))))
                .andExpect(status().isForbidden());
    }

    @Test
    void leavesPublicEndpointsOpen() throws Exception {
        mvc.perform(get("/api/public/ping"))
                .andExpect(status().isOk());
    }
}
