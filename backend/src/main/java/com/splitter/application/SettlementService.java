package com.splitter.application;

import com.splitter.application.port.ActivityLog;
import com.splitter.application.port.GroupRepository;
import com.splitter.application.port.SettlementRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.SettlementId;
import com.splitter.domain.UserId;
import com.splitter.domain.activity.ActivityDetails.SettlementDeleted;
import com.splitter.domain.activity.ActivityDetails.SettlementRecorded;
import com.splitter.domain.group.Group;
import com.splitter.domain.settlement.Payment;
import com.splitter.domain.settlement.Settlement;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Recording that one member paid another back, and undoing a mistaken record.
 *
 * <p>The amount is not checked against what is owed. Paying more simply flips who owes
 * whom, which is how people settle in practice (rounding up to ₹500), and a cap would tie
 * the write to a balance that could change at the same moment.
 */
@Service
public class SettlementService {

    private final GroupRepository groups;
    private final SettlementRepository settlements;
    private final ActivityLog activity;
    private final Clock clock;

    SettlementService(GroupRepository groups, SettlementRepository settlements, ActivityLog activity, Clock clock) {
        this.groups = groups;
        this.settlements = settlements;
        this.activity = activity;
        this.clock = clock;
    }

    /**
     * @throws IllegalArgumentException       if from and to are the same, or the amount is not positive
     * @throws ParticipantNotInGroupException if either person is not in the group
     */
    @Transactional
    public Settlement record(GroupId groupId, UserId caller, UserId from, UserId to, Money amount) {
        Group group = lockedGroup(groupId, caller);
        Payment payment = new Payment(from, to, amount);
        Stream.of(from, to)
                .filter(user -> !group.isMember(user))
                .findFirst()
                .ifPresent(user -> {
                    throw new ParticipantNotInGroupException(group.id(), user);
                });
        Settlement recorded = settlements.create(group.id(), payment, caller, now());
        activity.append(group.id(), caller, new SettlementRecorded(recorded.id(), payment), recorded.recordedAt());
        return recorded;
    }

    @Transactional(readOnly = true)
    public Page<Settlement> list(GroupId groupId, UserId caller, Optional<PageCursor> after, int limit) {
        Page.requireValidLimit(limit);
        Group group = groups.findByIdForMember(groupId, caller)
                .orElseThrow(() -> new GroupNotFoundException(groupId));
        return Page.fromOneExtra(settlements.findPage(group.id(), after, limit + 1), limit,
                settlement -> new PageCursor(settlement.recordedAt(), settlement.id().value()));
    }

    /** Soft: kept as history, no longer counted. */
    @Transactional
    public void delete(GroupId groupId, SettlementId id, UserId caller) {
        Group group = lockedGroup(groupId, caller);
        Settlement settlement = settlements.findInGroup(group.id(), id)
                .orElseThrow(() -> new SettlementNotFoundException(group.id(), id));
        Instant now = now();
        settlements.delete(settlement, now);
        activity.append(group.id(), caller, new SettlementDeleted(id, settlement.payment()), now);
    }

    private Group lockedGroup(GroupId id, UserId caller) {
        return groups.lockForMember(id, caller).orElseThrow(() -> new GroupNotFoundException(id));
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }
}
