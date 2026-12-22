package com.splitter;

import com.splitter.application.InviteService;
import com.splitter.application.port.GroupRepository;
import com.splitter.application.port.UserRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.invite.InviteToken;
import com.splitter.domain.user.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static com.splitter.TestPrincipals.signUp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A double-clicked "Join". Both requests see "not a member yet" and both insert; the
 * membership key lets one through. The other must get the group too, not an error.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class JoinRaceIT {

    @Autowired
    UserRepository users;

    @Autowired
    GroupRepository groups;

    @Autowired
    InviteService invites;

    @Autowired
    TransactionTemplate transactions;

    @Autowired
    JdbcTemplate jdbc;

    private final ExecutorService pool = Executors.newFixedThreadPool(2);

    @AfterEach
    void stopThreads() {
        pool.shutdownNow();
    }

    @Test
    @DisplayName("two joins at once both succeed, with one membership and one feed entry")
    void bothJoinsSucceed() throws Exception {
        User asha = signUp(users, "Asha");
        User bharat = signUp(users, "Bharat");
        GroupId group = groups.create(GroupName.of("Goa Trip"), asha.id(), Instant.now()).id();
        InviteToken token = invites.issue(group, asha.id()).token();

        CountDownLatch firstJoined = new CountDownLatch(1);
        CountDownLatch mayCommit = new CountDownLatch(1);

        // 1. The first click joins, and its transaction is held open before committing.
        Future<?> first = pool.submit(() -> transactions.executeWithoutResult(status -> {
            invites.accept(token, bharat.id());
            firstJoined.countDown();
            await(mayCommit);
        }));
        assertThat(firstJoined.await(10, TimeUnit.SECONDS)).isTrue();

        // 2. The second cannot see the uncommitted membership, so it inserts too, and MySQL
        //    makes it wait on the key.
        Future<Group> second = pool.submit(() -> invites.accept(token, bharat.id()));
        assertThatThrownBy(() -> second.get(750, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);

        // 3. The first commits, so the second's insert is a duplicate.
        mayCommit.countDown();
        first.get(10, TimeUnit.SECONDS);
        assertThat(second.get(10, TimeUnit.SECONDS).isMember(bharat.id())).isTrue();

        assertThat(count("select count(*) from group_members where group_id = ? and user_id = ?",
                group.value(), bharat.id().value())).isEqualTo(1);
        assertThat(count("select count(*) from activity where group_id = ? and type = 'MEMBER_JOINED'",
                group.value())).isEqualTo(1);
    }

    private long count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for the test to release the transaction");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
