package com.splitter;

import com.splitter.application.ExpenseCommand;
import com.splitter.application.ExpenseService;
import com.splitter.application.MembershipService;
import com.splitter.application.OutstandingBalanceException;
import com.splitter.application.port.GroupRepository;
import com.splitter.application.port.UserRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.expense.Description;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.split.SplitInput;
import com.splitter.domain.split.SplitType;
import com.splitter.domain.user.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.List;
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
 * Write skew, prevented. Two transactions that each check a valid state — "Bharat is a
 * member" and "Bharat owes nothing" — must not both commit when together they leave Bharat
 * outside the group still owing money. The group lock makes the second wait for the first
 * and then see what it committed.
 *
 * <p>Driven with real threads and real transactions against MySQL, because that is the only
 * place the anomaly exists. The interleaving is forced with latches, not left to timing; the
 * one timed step only asserts that a blocked call is still blocked.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class GroupLockIT {

    @Autowired
    UserRepository users;

    @Autowired
    GroupRepository groups;

    @Autowired
    ExpenseService expenses;

    @Autowired
    MembershipService memberships;

    @Autowired
    TransactionTemplate transactions;

    private final ExecutorService pool = Executors.newFixedThreadPool(2);

    @AfterEach
    void stopThreads() {
        pool.shutdownNow();
    }

    @Test
    @DisplayName("leaving waits for an expense being added, then sees it and is refused")
    void leaveWaitsForTheExpenseAndSeesIt() throws Exception {
        User asha = signUp(users, "Asha");
        User bharat = signUp(users, "Bharat");
        Group created = groups.create(GroupName.of("Goa Trip"), asha.id(), Instant.now());
        GroupId group = groups.save(created.withMember(bharat.id(), Instant.now())).id();

        CountDownLatch expenseWritten = new CountDownLatch(1);
        CountDownLatch mayCommit = new CountDownLatch(1);

        // 1. Asha adds an expense Bharat owes half of, and holds her transaction open.
        Future<?> adding = pool.submit(() -> transactions.executeWithoutResult(status -> {
            expenses.add(group, asha.id(), new ExpenseCommand(Description.of("Dinner"), Money.ofRupees("100"),
                    asha.id(), SplitType.EQUAL, List.of(SplitInput.of(asha.id()), SplitInput.of(bharat.id()))));
            expenseWritten.countDown();
            await(mayCommit);
        }));
        assertThat(expenseWritten.await(10, TimeUnit.SECONDS)).isTrue();

        // 2. Bharat tries to leave while that transaction is still open.
        Future<Throwable> leaving = pool.submit(() -> {
            try {
                memberships.leave(group, bharat.id());
                return null;
            } catch (Throwable failure) {
                return failure;
            }
        });

        // Without the lock he would read a zero balance (the expense is uncommitted) and leave.
        assertThatThrownBy(() -> leaving.get(750, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);

        // 3. Asha commits. Bharat's leave gets the lock, reads afresh, and sees he owes ₹50.
        mayCommit.countDown();
        adding.get(10, TimeUnit.SECONDS);
        assertThat(leaving.get(10, TimeUnit.SECONDS))
                .isInstanceOf(OutstandingBalanceException.class)
                .hasMessageContaining("still owes ₹50.00");
        assertThat(groups.findByIdForMember(group, bharat.id())).isPresent();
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
