package com.splitter.application;

import com.splitter.domain.user.AuthProvider;
import com.splitter.domain.user.ExternalIdentity;
import com.splitter.domain.user.User;
import com.splitter.domain.user.UserProfile;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserProvisioningServiceTest {

    private static final ExternalIdentity ASHA =
            new ExternalIdentity(AuthProvider.GOOGLE, "google-sub-1");

    private final InMemoryUserRepository users = new InMemoryUserRepository();
    private final UserProvisioningService provisioning = new UserProvisioningService(users);

    private static UserProfile profile(String name, String email) {
        return new UserProfile(name, email, "https://example.test/avatar.png");
    }

    @Test
    void createsAUserOnFirstSignIn() {
        User user = provisioning.signIn(ASHA, profile("Asha", "asha@example.test"));

        assertThat(user.identity()).isEqualTo(ASHA);
        assertThat(user.profile().name()).isEqualTo("Asha");
        assertThat(users.size()).isEqualTo(1);
    }

    @Test
    void recognisesAReturningUserInsteadOfCreatingAnother() {
        User first = provisioning.signIn(ASHA, profile("Asha", "asha@example.test"));
        User second = provisioning.signIn(ASHA, profile("Asha", "asha@example.test"));

        assertThat(second.id()).isEqualTo(first.id());
        assertThat(users.size()).isEqualTo(1);
    }

    @Test
    void writesNothingWhenNothingHasChanged() {
        provisioning.signIn(ASHA, profile("Asha", "asha@example.test"));
        int writesAfterCreate = users.writes();

        provisioning.signIn(ASHA, profile("Asha", "asha@example.test"));

        assertThat(users.writes()).isEqualTo(writesAfterCreate);
    }

    @Test
    void refreshesAProfileThatHasChanged() {
        User first = provisioning.signIn(ASHA, profile("Asha", "asha@example.test"));

        User renamed = provisioning.signIn(ASHA, profile("Asha Sharma", "asha@example.test"));

        assertThat(renamed.id()).isEqualTo(first.id());
        assertThat(renamed.profile().name()).isEqualTo("Asha Sharma");
        assertThat(users.size()).isEqualTo(1);
    }

    @Test
    void followsAUserWhoChangesTheirEmailAddress() {
        User before = provisioning.signIn(ASHA, profile("Asha", "asha@example.test"));

        User after = provisioning.signIn(ASHA, profile("Asha", "asha@newjob.test"));

        assertThat(after.id()).isEqualTo(before.id());
        assertThat(after.profile().email()).isEqualTo("asha@newjob.test");
        assertThat(users.size()).isEqualTo(1);
    }

    @Test
    void treatsADifferentGoogleAccountAsADifferentUserEvenOnTheSameEmail() {
        User asha = provisioning.signIn(ASHA, profile("Asha", "shared@example.test"));

        User other = provisioning.signIn(
                new ExternalIdentity(AuthProvider.GOOGLE, "google-sub-2"),
                profile("Asha", "shared@example.test"));

        assertThat(other.id()).isNotEqualTo(asha.id());
        assertThat(users.size()).isEqualTo(2);
    }

    @Test
    void normalisesTheEmailAddressItStores() {
        User user = provisioning.signIn(ASHA, profile("Asha", "  Asha@Example.TEST  "));

        assertThat(user.profile().email()).isEqualTo("asha@example.test");
    }

    @Test
    void refusesAProfileWithoutAnEmailAddress() {
        assertThatThrownBy(() -> new UserProfile("Asha", "  ", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Email");
    }

    @Test
    void refusesAnIdentityWithoutASubject() {
        assertThatThrownBy(() -> new ExternalIdentity(AuthProvider.GOOGLE, ""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void mapsConfiguredProviderNamesAndRejectsUnknownOnes() {
        assertThat(AuthProvider.fromRegistrationId("google")).isEqualTo(AuthProvider.GOOGLE);
        assertThatThrownBy(() -> AuthProvider.fromRegistrationId("facebook"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
