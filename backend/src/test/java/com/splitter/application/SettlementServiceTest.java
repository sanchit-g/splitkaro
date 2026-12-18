package com.splitter.application;

import com.splitter.domain.activity.ActivityDetails;
import com.splitter.domain.activity.ActivityType;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.SettlementId;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.group.GroupName;
import com.splitter.domain.settlement.Settlement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SettlementServiceTest {

    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00.123456789Z");
    private static final UserId ASHA = UserId.of(1);
    private static final UserId BHARAT = UserId.of(2);
    private static final UserId CHETAN = UserId.of(3);
    private static final UserId MALLORY = UserId.of(9);

    private InMemoryGroupRepository groups;
    private InMemorySettlementRepository settlements;
    private InMemoryActivityLog activity;
    private SettlementService service;
    private GroupId trip;

    @BeforeEach
    void setUp() {
        groups = new InMemoryGroupRepository();
        settlements = new InMemorySettlementRepository();
        activity = new InMemoryActivityLog();
        service = new SettlementService(groups, settlements, activity, Clock.fixed(NOW, ZoneOffset.UTC));
        Group group = groups.create(GroupName.of("Goa Trip"), ASHA, NOW);
        trip = groups.save(group.withMember(BHARAT, NOW).withMember(CHETAN, NOW)).id();
    }

    @Test
    @DisplayName("any member may record a payment between two members")
    void records() {
        Settlement settlement = service.record(trip, CHETAN, BHARAT, ASHA, Money.ofRupees("100"));

        assertThat(settlement.payment().from()).isEqualTo(BHARAT);
        assertThat(settlement.payment().to()).isEqualTo(ASHA);
        assertThat(settlement.recordedBy()).isEqualTo(CHETAN);
        assertThat(settlement.recordedAt()).isEqualTo(Instant.parse("2026-03-01T10:00:00.123456Z"));
        assertThat(groups.lockedGroups()).containsExactly(trip);
    }

    @Test
    @DisplayName("both people must be in the group")
    void bothMustBeMembers() {
        assertThatThrownBy(() -> service.record(trip, ASHA, MALLORY, ASHA, Money.ofRupees("1")))
                .isInstanceOf(ParticipantNotInGroupException.class);
        assertThatThrownBy(() -> service.record(trip, ASHA, ASHA, MALLORY, Money.ofRupees("1")))
                .isInstanceOf(ParticipantNotInGroupException.class);
    }

    @Test
    @DisplayName("paying yourself, or nothing, is refused")
    void rejectsNonsense() {
        assertThatThrownBy(() -> service.record(trip, ASHA, ASHA, ASHA, Money.ofRupees("1")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.record(trip, ASHA, BHARAT, ASHA, Money.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("an outsider cannot record, list or delete")
    void outsiders() {
        assertThatThrownBy(() -> service.record(trip, MALLORY, BHARAT, ASHA, Money.ofRupees("1")))
                .isInstanceOf(GroupNotFoundException.class);
        assertThatThrownBy(() -> service.list(trip, MALLORY, Optional.empty(), 10))
                .isInstanceOf(GroupNotFoundException.class);
    }

    @Test
    @DisplayName("a deleted settlement is kept but no longer found, and deleting twice is not found")
    void softDeletes() {
        Settlement settlement = service.record(trip, ASHA, BHARAT, ASHA, Money.ofRupees("100"));

        service.delete(trip, settlement.id(), CHETAN);

        assertThat(settlements.isDeleted(settlement.id())).isTrue();
        assertThat(service.list(trip, ASHA, Optional.empty(), 10).items()).isEmpty();
        assertThatThrownBy(() -> service.delete(trip, settlement.id(), ASHA))
                .isInstanceOf(SettlementNotFoundException.class);
    }

    @Test
    @DisplayName("an unknown id is not found")
    void unknown() {
        assertThatThrownBy(() -> service.delete(trip, SettlementId.of(404), ASHA))
                .isInstanceOf(SettlementNotFoundException.class);
    }

    @Test
    @DisplayName("the list pages newest first with a cursor")
    void pages() {
        Settlement first = service.record(trip, ASHA, BHARAT, ASHA, Money.ofRupees("1"));
        Settlement second = service.record(trip, ASHA, BHARAT, ASHA, Money.ofRupees("2"));
        Settlement third = service.record(trip, ASHA, BHARAT, ASHA, Money.ofRupees("3"));

        Page<Settlement> page1 = service.list(trip, ASHA, Optional.empty(), 2);
        Page<Settlement> page2 = service.list(trip, ASHA, page1.next(), 2);

        // Same instant from the fixed clock: the id breaks the tie.
        assertThat(page1.items()).containsExactly(third, second);
        assertThat(page2.items()).containsExactly(first);
        assertThat(page2.next()).isEmpty();
    }

    @Test
    @DisplayName("recording and deleting are both logged with the payment")
    void recordAndDeleteAreLogged() {
        Settlement settlement = service.record(trip, CHETAN, BHARAT, ASHA, Money.ofRupees("100"));
        service.delete(trip, settlement.id(), ASHA);

        assertThat(activity.all()).extracting(entry -> entry.details()).containsExactly(
                new ActivityDetails.SettlementRecorded(settlement.id(), settlement.payment()),
                new ActivityDetails.SettlementDeleted(settlement.id(), settlement.payment()));
        assertThat(activity.all()).extracting(entry -> entry.actor()).containsExactly(CHETAN, ASHA);
        assertThat(activity.all().getFirst().at()).isEqualTo(settlement.recordedAt());
    }

    @Test
    @DisplayName("a refused settlement logs nothing")
    void refusedIsNotLogged() {
        assertThatThrownBy(() -> service.record(trip, ASHA, BHARAT, MALLORY, Money.ofRupees("100")))
                .isInstanceOf(ParticipantNotInGroupException.class);
        assertThat(activity.types()).isEmpty();
    }
}
