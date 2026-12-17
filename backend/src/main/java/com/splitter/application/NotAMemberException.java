package com.splitter.application;

import com.splitter.domain.GroupId;
import com.splitter.domain.UserId;

/** The person named is not in the group, so there is nothing to remove. */
public class NotAMemberException extends RuntimeException {

    public NotAMemberException(GroupId group, UserId user) {
        super(user + " is not a member of " + group);
    }
}
