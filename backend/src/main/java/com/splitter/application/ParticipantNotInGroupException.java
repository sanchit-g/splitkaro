package com.splitter.application;

import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;

/**
 * An expense named a payer or participant who is not in the group. The caller is a member,
 * so saying who is safe; it reveals nothing they could not see on the group's page.
 */
public class ParticipantNotInGroupException extends RuntimeException {

    public ParticipantNotInGroupException(GroupId group, UserId user) {
        super(user + " is not a member of " + group);
    }
}
