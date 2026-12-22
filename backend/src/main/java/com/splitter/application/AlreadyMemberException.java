package com.splitter.application;

import com.splitter.domain.GroupId;

/**
 * Someone was added to a group they had, by the time of the write, already joined. Only a
 * race gets here: the membership is checked first, and this is the storage key catching two
 * joins that both passed the check.
 */
public class AlreadyMemberException extends RuntimeException {

    public AlreadyMemberException(GroupId group, Throwable cause) {
        super("Already a member of " + group, cause);
    }
}
