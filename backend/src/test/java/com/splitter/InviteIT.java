package com.splitter;

import com.jayway.jsonpath.JsonPath;
import com.splitter.application.port.UserRepository;
import com.splitter.domain.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

import static com.splitter.TestPrincipals.principalFor;
import static com.splitter.TestPrincipals.signUp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Invite links over HTTP: issuing, previewing, redeeming and retiring. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class InviteIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    private User alice;
    private User bob;
    private long group;

    @BeforeEach
    void setUp() throws Exception {
        alice = signUp(users, "Alice");
        bob = signUp(users, "Bob");
        String body = mvc.perform(post("/api/groups")
                        .with(oidcLogin().oidcUser(principalFor(alice)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Goa Trip\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        group = ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String issueAs(User user) throws Exception {
        String body = mvc.perform(post("/api/groups/" + group + "/invite")
                        .with(oidcLogin().oidcUser(principalFor(user)))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    @Test
    @DisplayName("a member gets a link")
    void memberGetsALink() throws Exception {
        assertThat(issueAs(alice)).isNotBlank();
    }

    @Test
    @DisplayName("a stranger asking for a link is told the group does not exist")
    void strangerCannotIssue() throws Exception {
        mvc.perform(post("/api/groups/" + group + "/invite")
                        .with(oidcLogin().oidcUser(principalFor(bob)))
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("anyone holding a link can see what it leads to without signing in")
    void previewIsPublic() throws Exception {
        String token = issueAs(alice);

        mvc.perform(get("/api/public/invites/" + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupName").value("Goa Trip"))
                .andExpect(jsonPath("$.memberCount").value(1));
    }

    @Test
    @DisplayName("an unknown token previews nothing")
    void previewUnknownToken() throws Exception {
        mvc.perform(get("/api/public/invites/not-a-real-token"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("redeeming a link joins the group, which is then visible")
    void acceptJoins() throws Exception {
        String token = issueAs(alice);

        mvc.perform(post("/api/invites/" + token + "/accept")
                        .with(oidcLogin().oidcUser(principalFor(bob)))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members.length()").value(2));

        mvc.perform(get("/api/groups/" + group).with(oidcLogin().oidcUser(principalFor(bob))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("redeeming needs a signed-in caller")
    void acceptNeedsAuth() throws Exception {
        String token = issueAs(alice);

        mvc.perform(post("/api/invites/" + token + "/accept").with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("opening the same link twice is not an error")
    void acceptTwice() throws Exception {
        String token = issueAs(alice);
        mvc.perform(post("/api/invites/" + token + "/accept")
                .with(oidcLogin().oidcUser(principalFor(bob))).with(csrf()));

        mvc.perform(post("/api/invites/" + token + "/accept")
                        .with(oidcLogin().oidcUser(principalFor(bob)))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.members.length()").value(2));
    }

    @Test
    @DisplayName("issuing a new link retires the old one")
    void issuingAgainRetiresTheOldLink() throws Exception {
        String first = issueAs(alice);
        String second = issueAs(alice);

        assertThat(second).isNotEqualTo(first);
        mvc.perform(post("/api/invites/" + first + "/accept")
                        .with(oidcLogin().oidcUser(principalFor(bob)))
                        .with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/invites/" + second + "/accept")
                        .with(oidcLogin().oidcUser(principalFor(bob)))
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("a revoked link stops working")
    void revokedLinkStopsWorking() throws Exception {
        String token = issueAs(alice);

        mvc.perform(delete("/api/groups/" + group + "/invite")
                        .with(oidcLogin().oidcUser(principalFor(alice)))
                        .with(csrf()))
                .andExpect(status().isNoContent());

        mvc.perform(post("/api/invites/" + token + "/accept")
                        .with(oidcLogin().oidcUser(principalFor(bob)))
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a member who joined by link can invite others")
    void joinedMemberCanInvite() throws Exception {
        String token = issueAs(alice);
        mvc.perform(post("/api/invites/" + token + "/accept")
                .with(oidcLogin().oidcUser(principalFor(bob))).with(csrf()));

        assertThat(issueAs(bob)).isNotBlank();
    }
}
