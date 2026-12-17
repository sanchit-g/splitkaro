package com.splitter.application.port;

import com.splitter.domain.GroupId;
import com.splitter.domain.invite.Invite;

import java.util.Optional;

/** Storage for the standing invitation of each group. At most one is live at a time. */
public interface InviteRepository {

    Optional<Invite> findByGroup(GroupId group);

    /** Looks an invitation up by the hash of the token presented. */
    Optional<Invite> findByTokenHash(String tokenHash);

    /** Stores this invitation as the group's only one, replacing any it already had. */
    Invite replaceForGroup(Invite invite);

    /** Removes the group's invitation, if it has one. Silent when it does not. */
    void deleteForGroup(GroupId group);
}
