package com.splitter.infrastructure.persistence.activity;

import com.splitter.domain.ExpenseId;
import com.splitter.domain.Money;
import com.splitter.domain.SettlementId;
import com.splitter.domain.UserId;
import com.splitter.domain.activity.ActivityDetails;
import com.splitter.domain.activity.ActivityDetails.ExpenseAdded;
import com.splitter.domain.activity.ActivityDetails.ExpenseDeleted;
import com.splitter.domain.activity.ActivityDetails.ExpenseUpdated;
import com.splitter.domain.activity.ActivityDetails.GroupCreated;
import com.splitter.domain.activity.ActivityDetails.GroupRenamed;
import com.splitter.domain.activity.ActivityDetails.MemberJoined;
import com.splitter.domain.activity.ActivityDetails.MemberLeft;
import com.splitter.domain.activity.ActivityDetails.MemberRemoved;
import com.splitter.domain.activity.ActivityDetails.SettlementDeleted;
import com.splitter.domain.activity.ActivityDetails.SettlementRecorded;
import com.splitter.domain.activity.ActivityType;
import com.splitter.domain.activity.ExpenseSummary;
import com.splitter.domain.expense.Description;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.settlement.Payment;
import com.splitter.domain.split.SplitType;
import com.splitter.infrastructure.persistence.activity.ActivityJsonMapper.Stored;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ActivityJsonMapperTest {

    private static final UserId ASHA = UserId.of(1);
    private static final UserId BHARAT = UserId.of(2);
    private static final ExpenseSummary DINNER =
            new ExpenseSummary(Description.of("Dinner \"at\" Thalassa ✓"), Money.ofRupees("300.50"), ASHA, SplitType.EQUAL);
    private static final ExpenseSummary DINNER_LATER =
            new ExpenseSummary(Description.of("Dinner"), Money.ofRupees("450"), BHARAT, SplitType.SHARES);
    private static final Payment PAYMENT = new Payment(BHARAT, ASHA, Money.ofRupees("100"));

    static List<ActivityDetails> oneOfEach() {
        return List.of(
                new GroupCreated(GroupName.of("Goa Trip")),
                new GroupRenamed(GroupName.of("Goa Trip"), GroupName.of("Goa 2026")),
                new MemberJoined(),
                new MemberLeft(),
                new MemberRemoved(BHARAT),
                new ExpenseAdded(ExpenseId.of(7), DINNER),
                new ExpenseUpdated(ExpenseId.of(7), DINNER, DINNER_LATER, true),
                new ExpenseDeleted(ExpenseId.of(7), DINNER),
                new SettlementRecorded(SettlementId.of(4), PAYMENT),
                new SettlementDeleted(SettlementId.of(4), PAYMENT));
    }

    @ParameterizedTest
    @MethodSource("oneOfEach")
    void everyTypeSurvivesTheRoundTrip(ActivityDetails details) {
        Stored stored = ActivityJsonMapper.toStored(details);

        assertThat(stored.type()).isEqualTo(details.type().name());
        assertThat(ActivityJsonMapper.fromStored(stored.type(), stored.subjectId(), stored.details()))
                .isEqualTo(details);
    }

    @Test
    void theListAboveReallyHasOneOfEach() {
        assertThat(oneOfEach()).extracting(ActivityDetails::type).containsExactlyInAnyOrder(ActivityType.values());
    }

    @Test
    void idsGoInTheSubjectColumnAndMoneyIsStoredInPaise() {
        Stored stored = ActivityJsonMapper.toStored(new ExpenseAdded(ExpenseId.of(7), DINNER));

        assertThat(stored.subjectId()).isEqualTo(7L);
        assertThat(stored.details()).contains("\"amountPaise\":30050").doesNotContain("\"expense\"");
    }

    @Test
    void readsTheFormatAsWrittenOnDisk() {
        // A row as it sits in the table. If this breaks, old rows would stop reading.
        String onDisk = "{\"from\":2,\"to\":1,\"amountPaise\":10000}";

        assertThat(ActivityJsonMapper.fromStored("SETTLEMENT_RECORDED", 4L, onDisk))
                .isEqualTo(new SettlementRecorded(SettlementId.of(4), PAYMENT));
        assertThat(Arrays.stream(ActivityType.values()).map(Enum::name))
                .allMatch(name -> name.length() <= 32, "fits VARCHAR(32)");
    }
}
