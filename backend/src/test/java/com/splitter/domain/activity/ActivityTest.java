package com.splitter.domain.activity;

import com.splitter.domain.ActivityId;
import com.splitter.domain.ExpenseId;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.SettlementId;
import com.splitter.domain.UserId;
import com.splitter.domain.activity.ActivityDetails.ExpenseAdded;
import com.splitter.domain.activity.ActivityDetails.ExpenseUpdated;
import com.splitter.domain.activity.ActivityDetails.GroupCreated;
import com.splitter.domain.activity.ActivityDetails.MemberJoined;
import com.splitter.domain.activity.ActivityDetails.MemberRemoved;
import com.splitter.domain.activity.ActivityDetails.SettlementRecorded;
import com.splitter.domain.expense.Description;
import com.splitter.domain.expense.ExpenseDetails;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.settlement.Payment;
import com.splitter.domain.split.SplitCalculator;
import com.splitter.domain.split.SplitInput;
import com.splitter.domain.split.SplitType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ActivityTest {

    private static final UserId ASHA = UserId.of(1);
    private static final UserId BHARAT = UserId.of(2);
    private static final UserId CHETAN = UserId.of(3);
    private static final SplitCalculator CALCULATOR = SplitCalculator.withDefaults();
    private static final Instant AT = Instant.parse("2026-03-01T10:00:00Z");

    @Test
    void theTypeComesFromTheDetails() {
        Activity activity = activity(ASHA, new GroupCreated(GroupName.of("Goa Trip")));

        assertThat(activity.type()).isEqualTo(ActivityType.GROUP_CREATED);
    }

    @Test
    void everyDetailsRecordHasItsOwnType() {
        // One record per type and no two sharing one, so the mapping both ways is total.
        assertThat(ActivityDetails.class.getPermittedSubclasses()).hasSize(ActivityType.values().length);
    }

    @Test
    void mentionedUsersPutsTheActorFirstAndHasNoDuplicates() {
        Payment payment = new Payment(BHARAT, ASHA, Money.ofRupees("100"));
        Activity activity = activity(ASHA, new SettlementRecorded(SettlementId.of(4), payment));

        assertThat(activity.mentionedUsers()).containsExactly(ASHA, BHARAT);
    }

    @Test
    void aRemovalNamesWhoWasRemoved() {
        Activity activity = activity(ASHA, new MemberRemoved(CHETAN));

        assertThat(activity.mentionedUsers()).containsExactly(ASHA, CHETAN);
    }

    @Test
    void joiningNamesOnlyTheActor() {
        assertThat(activity(BHARAT, new MemberJoined()).mentionedUsers()).containsExactly(BHARAT);
    }

    @Test
    void anAddedExpenseKeepsTheValuesItHadThen() {
        ExpenseDetails details = equalSplit("300.00", ASHA, ASHA, BHARAT);
        ExpenseAdded added = new ExpenseAdded(ExpenseId.of(7), ExpenseSummary.of(details));

        assertThat(added.summary().amount()).isEqualTo(Money.ofRupees("300.00"));
        assertThat(added.summary().description()).isEqualTo(Description.of("Dinner"));
        assertThat(added.summary().paidBy()).isEqualTo(ASHA);
        assertThat(added.summary().splitType()).isEqualTo(SplitType.EQUAL);
    }

    @Test
    void anUpdateRecordsBeforeAndAfter() {
        ExpenseUpdated updated = ExpenseUpdated.between(ExpenseId.of(7),
                equalSplit("400.00", ASHA, ASHA, BHARAT), equalSplit("450.00", BHARAT, ASHA, BHARAT));

        assertThat(updated.before().amount()).isEqualTo(Money.ofRupees("400.00"));
        assertThat(updated.after().amount()).isEqualTo(Money.ofRupees("450.00"));
        assertThat(updated.mentionedUsers()).containsExactlyInAnyOrder(ASHA, BHARAT);
        assertThat(updated.sharesChanged()).isTrue();
    }

    @Test
    void anUpdateNoticesSharesMovingEvenWhenTheSummaryIsTheSame() {
        ExpenseDetails before = equalSplit("300.00", ASHA, ASHA, BHARAT);
        ExpenseDetails after = equalSplit("300.00", ASHA, ASHA, BHARAT, CHETAN);

        ExpenseUpdated updated = ExpenseUpdated.between(ExpenseId.of(7), before, after);

        assertThat(updated.before()).isEqualTo(updated.after());
        assertThat(updated.sharesChanged()).isTrue();
    }

    @Test
    void aDescriptionOnlyEditDoesNotCountAsMovingShares() {
        ExpenseDetails before = equalSplit("300.00", ASHA, ASHA, BHARAT);
        ExpenseDetails after = ExpenseDetails.split(Description.of("Dinner at Thalassa"), before.amount(),
                ASHA, SplitType.EQUAL, before.inputs(), CALCULATOR);

        assertThat(ExpenseUpdated.between(ExpenseId.of(7), before, after).sharesChanged()).isFalse();
    }

    @Test
    void requiresEveryPart() {
        assertThatThrownBy(() -> new Activity(ActivityId.of(1), GroupId.of(1), null, new MemberJoined(), AT))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new MemberRemoved(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void idMustBePositive() {
        assertThatThrownBy(() -> ActivityId.of(0)).isInstanceOf(IllegalArgumentException.class);
    }

    private static Activity activity(UserId actor, ActivityDetails details) {
        return new Activity(ActivityId.of(1), GroupId.of(9), actor, details, AT);
    }

    private static ExpenseDetails equalSplit(String amount, UserId payer, UserId... among) {
        return ExpenseDetails.split(Description.of("Dinner"), Money.ofRupees(amount), payer, SplitType.EQUAL,
                List.of(among).stream().map(SplitInput::of).toList(), CALCULATOR);
    }
}
