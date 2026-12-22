package com.splitter.application;

import com.splitter.application.port.ActivityLog;
import com.splitter.application.port.GroupRepository;
import com.splitter.application.port.InviteRepository;
import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;
import com.splitter.domain.activity.ActivityDetails.MemberJoined;
import com.splitter.domain.group.Group;
import com.splitter.domain.invite.Invite;
import com.splitter.domain.invite.InviteToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Issuing invite links and redeeming them.
 *
 * <p>Any member may invite, which is how people actually share expenses: the person who
 * created the group is rarely the one adding the last friend to it.
 */
@Service
public class InviteService {

    private final GroupRepository groups;
    private final InviteRepository invites;
    private final ActivityLog activity;
    private final TransactionOperations transactions;
    private final Clock clock;

    InviteService(GroupRepository groups, InviteRepository invites, ActivityLog activity,
                  TransactionOperations transactions, Clock clock) {
        this.groups = groups;
        this.invites = invites;
        this.activity = activity;
        this.transactions = transactions;
        this.clock = clock;
    }

    /**
     * Issues a link for a group the caller is in, replacing any link it already had.
     *
     * <p>There is no way to read an existing link back, because the token is not stored.
     * That is the price of storing only hashes, and it is paid here: asking for a link is
     * always asking for a new one, and the old one stops working.
     */
    @Transactional
    public InviteLink issue(GroupId id, UserId caller) {
        Group group = visibleTo(id, caller);
        InviteToken token = InviteToken.generate();
        invites.replaceForGroup(Invite.neverExpiring(group.id(), token, caller, clock.instant()));
        return new InviteLink(group.id(), token);
    }

    /** Stops the current link working, without issuing another. */
    @Transactional
    public void revoke(GroupId id, UserId caller) {
        visibleTo(id, caller);
        invites.deleteForGroup(id);
    }

    /** What to show someone who opened a link, before they have signed in. */
    @Transactional(readOnly = true)
    public InvitePreview preview(InviteToken token) {
        Group group = groupBehind(token);
        return new InvitePreview(group.name(), group.memberCount());
    }

    /**
     * Puts the joiner in the group the link points at.
     *
     * <p>Joining twice is not an error. People open the same link again, and the honest
     * answer to "add me to a group I am already in" is the group — with no second
     * "joined" in the feed.
     *
     * <p>Not locked: a new member owes nothing, so joining cannot break a balance rule. Two
     * joins by the same person at once (a double click) both pass the check and collide on
     * the membership key. The loser's transaction rolls back with its feed entry, and it is
     * tried once more: a fresh transaction sees the membership and answers with the group.
     *
     * <p>The transaction is explicit rather than {@code @Transactional} because the retry has
     * to happen outside the one that failed, which can only roll back.
     */
    public Group accept(InviteToken token, UserId joiner) {
        try {
            return transactions.execute(status -> join(token, joiner));
        } catch (AlreadyMemberException lostTheRace) {
            return transactions.execute(status -> join(token, joiner));
        }
    }

    private Group join(InviteToken token, UserId joiner) {
        Group group = groupBehind(token);
        if (group.isMember(joiner)) {
            return group;
        }
        Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        Group joined = groups.save(group.withMember(joiner, now));
        activity.append(joined.id(), joiner, new MemberJoined(), now);
        return joined;
    }

    private Group groupBehind(InviteToken token) {
        Invite invite = invites.findByTokenHash(token.hash())
                .orElseThrow(InviteNotFoundException::new);
        Instant now = clock.instant();
        if (invite.isExpired(now)) {
            throw new InviteExpiredException();
        }
        // The one place an unscoped read is right: the person redeeming a link is, by
        // definition, not yet a member of the group it leads to.
        return groups.findByIdRegardlessOfMembership(invite.group())
                .orElseThrow(InviteNotFoundException::new);
    }

    private Group visibleTo(GroupId id, UserId caller) {
        return groups.findByIdForMember(id, caller)
                .orElseThrow(() -> new GroupNotFoundException(id));
    }
}
