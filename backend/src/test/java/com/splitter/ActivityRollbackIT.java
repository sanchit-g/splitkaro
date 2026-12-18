package com.splitter;

import com.splitter.application.ExpenseCommand;
import com.splitter.application.ExpenseService;
import com.splitter.application.GroupService;
import com.splitter.application.port.ActivityLog;
import com.splitter.application.port.UserRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.activity.ActivityDetails;
import com.splitter.domain.expense.Description;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.split.SplitInput;
import com.splitter.domain.split.SplitType;
import com.splitter.domain.user.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static com.splitter.TestPrincipals.signUp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.doThrow;

/**
 * The same-transaction rule, proved the hard way: when writing the feed entry fails, the
 * change it describes must not be there either.
 *
 * <p>A class of its own because the spy changes the Spring context, and every other IT
 * shares the unmodified one.
 */
@SpringBootTest
@Import(TestcontainersConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class ActivityRollbackIT {

    @Autowired
    UserRepository users;

    @Autowired
    GroupService groups;

    @Autowired
    ExpenseService expenses;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    TransactionTemplate transactions;

    @MockitoSpyBean
    ActivityLog activity;

    @Test
    @DisplayName("if the feed entry cannot be written, the expense is rolled back with it")
    void expenseRollsBackWithItsEntry() {
        User asha = signUp(users, "Asha");
        GroupId group = groups.create(asha.id(), GroupName.of("Goa Trip")).id();
        // Stubbed inside a transaction: the call passes through the real adapter's
        // MANDATORY-propagation proxy before Mockito sees it.
        transactions.executeWithoutResult(status -> doThrow(new DataAccessResourceFailureException("insert failed"))
                .when(activity).append(any(), any(), isA(ActivityDetails.ExpenseAdded.class), any()));

        ExpenseCommand dinner = new ExpenseCommand(Description.of("Dinner"), Money.ofRupees("300"), asha.id(),
                SplitType.EQUAL, List.of(SplitInput.of(asha.id())));
        assertThatThrownBy(() -> expenses.add(group, asha.id(), dinner))
                .isInstanceOf(DataAccessResourceFailureException.class);

        assertThat(jdbc.queryForObject("select count(*) from expenses where group_id = ?", Long.class, group.value()))
                .isZero();
        assertThat(jdbc.queryForObject("select count(*) from activity where group_id = ?", Long.class, group.value()))
                .as("only GROUP_CREATED").isEqualTo(1L);
    }

    @Test
    @DisplayName("appending outside a transaction is refused rather than committed on its own")
    void appendNeedsATransaction() {
        User asha = signUp(users, "Asha");
        GroupId group = groups.create(asha.id(), GroupName.of("Goa Trip")).id();

        assertThatThrownBy(() -> activity.append(group, asha.id(), new ActivityDetails.MemberJoined(),
                java.time.Instant.now()))
                .isInstanceOf(org.springframework.transaction.IllegalTransactionStateException.class);
    }
}
