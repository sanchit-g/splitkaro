package com.splitter.application;

import com.splitter.application.port.GroupRepository;
import com.splitter.application.port.LedgerQueries;
import com.splitter.domain.GroupId;
import com.splitter.domain.Money;
import com.splitter.domain.UserId;
import com.splitter.domain.group.Group;
import com.splitter.domain.settlement.Ledger;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    MembershipService(GroupRepository groups, LedgerQueries ledgers) {
        this.groups = groups;
        this.ledgers = ledgers;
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
