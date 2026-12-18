package com.splitter.application;

import com.splitter.application.port.ActivityLog;
import com.splitter.application.port.GroupRepository;
import com.splitter.application.port.LedgerQueries;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.activity.ActivityDetails.MemberLeft;
import com.splitter.domain.activity.ActivityDetails.MemberRemoved;
import com.splitter.domain.group.Group;
import com.splitter.domain.settlement.Ledger;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Leaving a group, and being taken out of one.
 *
 * <p>Both take the group lock and then check the person is square: someone who owes money,
 * or is owed it, stays until they settle. The lock is what makes the check true at commit
 * time — without it, an expense naming them could be added in the same instant.
 */
@Service
public class MembershipService {

    private final GroupRepository groups;
    private final LedgerQueries ledgers;
    private final ActivityLog activity;
    private final Clock clock;

    MembershipService(GroupRepository groups, LedgerQueries ledgers, ActivityLog activity, Clock clock) {
        this.groups = groups;
        this.ledgers = ledgers;
        this.activity = activity;
        this.clock = clock;
    }

    /** The caller takes themselves out of a group they are in. */
    @Transactional
    public void leave(GroupId id, UserId caller) {
        Group group = visibleTo(id, caller);
        if (group.createdBy().equals(caller)) {
            throw new CannotRemoveCreatorException(id);
        }
        requireSettled(group, caller);
        groups.save(group.withoutMember(caller));
        // The membership row is hard-deleted; this entry is the record that they were here.
        activity.append(id, caller, new MemberLeft(), now());
    }

    /** The creator takes somebody else out. */
    @Transactional
    public void remove(GroupId id, UserId caller, UserId member) {
        Group group = visibleTo(id, caller);
        if (!group.createdBy().equals(caller)) {
            throw new NotGroupCreatorException(id);
        }
        if (member.equals(group.createdBy())) {
            throw new CannotRemoveCreatorException(id);
        }
        if (!group.isMember(member)) {
            throw new NotAMemberException(id, member);
        }
        requireSettled(group, member);
        groups.save(group.withoutMember(member));
        activity.append(id, caller, new MemberRemoved(member), now());
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private void requireSettled(Group group, UserId user) {
        Money balance = Ledger.of(ledgers.totalsFor(group.id())).balanceOf(user);
        if (!balance.isZero()) {
            throw new OutstandingBalanceException(group.id(), user, balance);
        }
    }

    /** Locked, because what follows checks a balance that must not change before commit. */
    private Group visibleTo(GroupId id, UserId caller) {
        return groups.lockForMember(id, caller)
                .orElseThrow(() -> new GroupNotFoundException(id));
    }
}
