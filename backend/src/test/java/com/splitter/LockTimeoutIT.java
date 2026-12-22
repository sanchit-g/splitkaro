package com.splitter;

import com.splitter.application.port.GroupRepository;
import com.splitter.application.port.UserRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.user.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static com.splitter.TestPrincipals.principalFor;
import static com.splitter.TestPrincipals.signUp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * A transaction stuck while holding a group's lock must not take the app down with it.
 * MySQL's default is to let every other writer wait 50 seconds, each holding one of the
 * pool's few connections; here they give up after 5 and say "try again".
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class LockTimeoutIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    @Autowired
    GroupRepository groups;

    @Autowired
    TransactionTemplate transactions;

    private final ExecutorService pool = Executors.newSingleThreadExecutor();

    @AfterEach
    void stopThreads() {
        pool.shutdownNow();
    }

    @Test
    @DisplayName("a write that cannot get the group lock fails fast with 503, and reads are unaffected")
    void writeGivesUp() throws Exception {
        User asha = signUp(users, "Asha");
        GroupId group = groups.create(GroupName.of("Goa Trip"), asha.id(), Instant.now()).id();
        String expenses = "/api/groups/" + group.value() + "/expenses";

        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Future<?> stuck = pool.submit(() -> transactions.executeWithoutResult(status -> {
            groups.lockForMember(group, asha.id());
            locked.countDown();
            try {
                release.await(60, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
        assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();

        try {
            Instant start = Instant.now();
            mvc.perform(post(expenses).with(oidcLogin().oidcUser(principalFor(asha))).with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"description":"Dinner","amount":"100","paidBy":%1$d,"splitType":"EQUAL",
                                     "participants":[{"userId":%1$d}]}""".formatted(asha.id().value())))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(header().string(HttpHeaders.RETRY_AFTER, "1"))
                    .andExpect(jsonPath("$.title").value("Service Unavailable"));
            assertThat(Duration.between(start, Instant.now()))
                    .isBetween(Duration.ofSeconds(4), Duration.ofSeconds(9));

            // Reads never take the lock, so they carry on while a writer is stuck.
            mvc.perform(get(expenses).with(oidcLogin().oidcUser(principalFor(asha)))).andExpect(status().isOk());
        } finally {
            release.countDown();
        }
        stuck.get(10, TimeUnit.SECONDS);
    }
}
