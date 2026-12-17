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
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Groups over HTTP, including who is allowed to see what. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class GroupIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    private User alice;
    private User bob;

    @BeforeEach
    void signUpEveryone() {
        alice = signUp(users, "Alice");
        bob = signUp(users, "Bob");
    }

    private long createGroupAs(User user, String name) throws Exception {
        String body = mvc.perform(post("/api/groups")
                        .with(oidcLogin().oidcUser(principalFor(user)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    @DisplayName("creating a group puts the creator in it")
    void createsWithCreatorAsMember() throws Exception {
        mvc.perform(post("/api/groups")
                        .with(oidcLogin().oidcUser(principalFor(alice)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Goa Trip\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Goa Trip"))
                .andExpect(jsonPath("$.createdBy").value(alice.id().value()))
                .andExpect(jsonPath("$.members.length()").value(1))
                .andExpect(jsonPath("$.members[0].id").value(alice.id().value()))
                .andExpect(jsonPath("$.members[0].name").value("Alice"));
    }

    @Test
    @DisplayName("creating needs a signed-in caller")
    void createNeedsAuth() throws Exception {
        mvc.perform(post("/api/groups")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Goa Trip\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("creating needs a CSRF token")
    void createNeedsCsrf() throws Exception {
        mvc.perform(post("/api/groups")
                        .with(oidcLogin().oidcUser(principalFor(alice)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Goa Trip\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("a blank name is refused")
    void rejectsBlankName() throws Exception {
        mvc.perform(post("/api/groups")
                        .with(oidcLogin().oidcUser(principalFor(alice)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"   \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("a name longer than the column is refused")
    void rejectsLongName() throws Exception {
        mvc.perform(post("/api/groups")
                        .with(oidcLogin().oidcUser(principalFor(alice)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + "x".repeat(101) + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("the list shows only the caller's own groups")
    void listsOnlyMine() throws Exception {
        createGroupAs(alice, "Alice Trip");
        createGroupAs(bob, "Bob Trip");

        mvc.perform(get("/api/groups").with(oidcLogin().oidcUser(principalFor(alice))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Alice Trip"))
                .andExpect(jsonPath("$[0].memberCount").value(1));
    }

    @Test
    @DisplayName("a member can read the group")
    void memberReadsGroup() throws Exception {
        long id = createGroupAs(alice, "Goa Trip");

        mvc.perform(get("/api/groups/" + id).with(oidcLogin().oidcUser(principalFor(alice))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    @DisplayName("a stranger is told the group does not exist, not that it is forbidden")
    void strangerGets404() throws Exception {
        long id = createGroupAs(alice, "Goa Trip");

        mvc.perform(get("/api/groups/" + id).with(oidcLogin().oidcUser(principalFor(bob))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("a group id that never existed answers the same way")
    void missingGroupGets404() throws Exception {
        mvc.perform(get("/api/groups/999999").with(oidcLogin().oidcUser(principalFor(bob))))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("the creator can rename")
    void creatorRenames() throws Exception {
        long id = createGroupAs(alice, "Goa Trip");

        mvc.perform(patch("/api/groups/" + id)
                        .with(oidcLogin().oidcUser(principalFor(alice)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Goa 2026\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Goa 2026"));
    }

    @Test
    @DisplayName("a stranger renaming gets 404, which tells them nothing")
    void strangerCannotRename() throws Exception {
        long id = createGroupAs(alice, "Goa Trip");

        mvc.perform(patch("/api/groups/" + id)
                        .with(oidcLogin().oidcUser(principalFor(bob)))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hijacked\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("the creator cannot leave their own group")
    void creatorCannotLeave() throws Exception {
        long id = createGroupAs(alice, "Goa Trip");

        mvc.perform(delete("/api/groups/" + id + "/members/me")
                        .with(oidcLogin().oidcUser(principalFor(alice)))
                        .with(csrf()))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("removing somebody who is not in the group is not found")
    void removingNonMember() throws Exception {
        long id = createGroupAs(alice, "Goa Trip");

        mvc.perform(delete("/api/groups/" + id + "/members/" + bob.id().value())
                        .with(oidcLogin().oidcUser(principalFor(alice)))
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }
}
